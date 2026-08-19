package site.viosmash.infra.util.aspect.log;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.HttpServletRequest;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.ApplicationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.expression.Expression;
import org.springframework.expression.common.TemplateParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import site.viosmash.infra.entity.ActivityLog;
import site.viosmash.infra.mq.event.ActivityLogEvent;
import site.viosmash.infra.repository.ActivityLogRepository;
import site.viosmash.infra.util.Util;
import site.viosmash.infra.util.enums.Status;
import site.viosmash.infra.util.enums.Module;
import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.dto.response.AuthResponse;

import java.lang.reflect.Method;
import java.util.List;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ActivityLogAspect {

    ApplicationContext applicationContext;

    Util util;

    HttpServletRequest request;

    EntityManager entityManager;

    LogSanitizer logSanitizer;

    SpelExpressionParser spelParser = new SpelExpressionParser();

    ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    static TemplateParserContext TEMPLATE_CONTEXT = new TemplateParserContext(); // prefix "#{" suffix "}"

    @Transactional
    @Around("@annotation(logActivity)")
    public Object around(ProceedingJoinPoint pjp, LogActivity logActivity) throws Throwable {

        String userAgent = null;
        String ipAddress = null;
        try {
            userAgent = request.getHeader("User-Agent");
            ipAddress = util.getIpAddress(request);
        } catch (Exception ignored) {}

        var event = ActivityLogEvent.builder()
                .module(logActivity.module().getValue())
                .action(logActivity.action().getValue())
                .ipAddress(ipAddress)
                .userAgent(userAgent)
                .browserName(util.resolveBrowser(userAgent))
                .osName(util.resolveOs(userAgent))
                .deviceType(util.resolveDeviceType(userAgent))
                .build();

        String resourceId = resolveResourceId(pjp);
        Object beforeSnapshot = null;
        if (resourceId != null && (logActivity.action() == Action.UPDATE || logActivity.action() == Action.DELETE)) {
            beforeSnapshot = getResourceSnapshot(logActivity.module(), resourceId);
        }

        Object result = null;
        Throwable error = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable ex) {
            error = ex;
            throw ex;
        } finally {
            Object afterSnapshot = null;
            if (error == null) {
                if (logActivity.action() == Action.CREATE) {
                    if (result != null && getEntityClassForModule(logActivity.module()) != null &&
                            getEntityClassForModule(logActivity.module()).isInstance(result)) {
                        afterSnapshot = result;
                    } else {
                        String createdId = resolveCreatedResourceId(pjp, result, logActivity.module());
                        if (createdId != null) {
                            afterSnapshot = getResourceSnapshot(logActivity.module(), createdId);
                        }
                    }
                } else if (logActivity.action() == Action.UPDATE) {
                    String updatedId = resourceId != null ? resourceId : resolveResourceId(pjp);
                    if (updatedId != null) {
                        afterSnapshot = getResourceSnapshot(logActivity.module(), updatedId);
                    }
                }
            }

            try {
                event.setPayloadBefore(logSanitizer.sanitizeAndSerialize(beforeSnapshot));
                event.setPayloadAfter(logSanitizer.sanitizeAndSerialize(afterSnapshot));
            } catch (Exception e) {
                log.warn("[ActivityLogAspect] Error sanitizing payload: {}", e.getMessage());
            }

            String description = ActivityLogContext.getDescription();
            if (description == null || description.isBlank()) {
                description = resolveSpEL(logActivity.description(), pjp, result);
            }
            if (description == null || description.isBlank()) {
                description = logActivity.module() + " - " + logActivity.action(); // fallback cuối cùng
            }
            event.setDescription(description);

            if (error != null) {
                event.setStatus(Status.FAILED.getValue());
                event.setErrorMessage(error.getMessage());
            } else {
                event.setStatus(Status.ACTIVE.getValue());
            }

            String userId = null;
            if (result instanceof AuthResponse authResponse && authResponse.getUser() != null) {
                userId = authResponse.getUser().getId();
            } else {
                try {
                    if (util.getUser() != null) {
                        userId = util.getUser().getId();
                    }
                } catch (Exception ignored) {}
            }
            event.setCreatedUser(userId);

            try {
                log.debug("[ActivityLogAspect] Publishing ActivityLogEvent: module={}, action={}, user={}, desc={}", 
                        event.getModule(), event.getAction(), event.getCreatedUser(), event.getDescription());
                applicationContext.publishEvent(event);
            } catch (Exception e) {
                log.error("[ActivityLogAspect] Failed to publish ActivityLogEvent: {}", e.getMessage());
            }
            ActivityLogContext.clear();
        }
    }

    private String resolveResourceId(ProceedingJoinPoint pjp) {
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        String[] paramNames = parameterNameDiscoverer.getParameterNames(method);
        Object[] args = pjp.getArgs();
        String id = null;
        if (paramNames != null && args != null) {
            for (int i = 0; i < args.length; i++) {
                if (paramNames[i].toLowerCase().contains("id") && args[i] instanceof String) {
                    id = (String) args[i];
                    break;
                }
            }
        }
        if (id == null && args != null) {
            for (Object arg : args) {
                if (arg != null && !isPrimitiveOrWrapperOrString(arg.getClass())) {
                    id = getPropertyAsString(arg, "id", "volumeId", "vmId", "networkId", "subnetId", "ticketId");
                    if (id != null) {
                        break;
                    }
                }
            }
        }
        return id;
    }

    private String resolveCreatedResourceId(ProceedingJoinPoint pjp, Object result, Module module) {
        if (module == Module.VIRTUAL_MACHINE) {
            Object[] args = pjp.getArgs();
            if (args != null && args.length > 0 && args[0] != null) {
                String name = getPropertyAsString(args[0], "name");
                if (name != null) {
                    try {
                        List<?> vms = entityManager.createQuery("SELECT vm FROM VirtualMachine vm WHERE vm.name = :name ORDER BY vm.createdAt DESC")
                                .setParameter("name", name)
                                .getResultList();
                        if (!vms.isEmpty()) {
                            return getPropertyAsString(vms.get(0), "id");
                        }
                    } catch (Exception ignored) {}
                }
            }
        }
        return null;
    }

    private Object getResourceSnapshot(Module module, String id) {
        if (id == null || module == null) return null;
        Class<?> entityClass = getEntityClassForModule(module);
        if (entityClass == null) return null;
        try {
            Object entity = entityManager.find(entityClass, id);
            if (entity != null) {
                return util.copy(entity, entityClass);
            }
        } catch (Exception e) {
            log.warn("[ActivityLogAspect] Failed to fetch snapshot for module {} and id {}: {}", module, id, e.getMessage());
        }
        return null;
    }

    private Class<?> getEntityClassForModule(Module module) {
        if (module == null) return null;
        return switch (module) {
            case VIRTUAL_MACHINE -> site.viosmash.infra.entity.VirtualMachine.class;
            case SERVER -> site.viosmash.infra.entity.Server.class;
            case VOLUME -> site.viosmash.infra.entity.Volume.class;
            case USER -> site.viosmash.infra.entity.User.class;
            case FIREWALL -> site.viosmash.infra.entity.Firewall.class;
            case NETWORK -> site.viosmash.infra.entity.Network.class;
            case ROUTER -> site.viosmash.infra.entity.Router.class;
            case SSH_KEY -> site.viosmash.infra.entity.SSHKey.class;
            case TICKET -> site.viosmash.infra.entity.Ticket.class;
            default -> null;
        };
    }

    private boolean isPrimitiveOrWrapperOrString(Class<?> clazz) {
        return clazz.isPrimitive() || 
               clazz == Boolean.class || 
               clazz == Byte.class || 
               clazz == Character.class || 
               clazz == Short.class || 
               clazz == Integer.class || 
               clazz == Long.class || 
               clazz == Float.class || 
               clazz == Double.class || 
               clazz == String.class;
    }

    private String getPropertyAsString(Object obj, String... propNames) {
        for (String propName : propNames) {
            try {
                java.lang.reflect.Field field = obj.getClass().getDeclaredField(propName);
                field.setAccessible(true);
                Object val = field.get(obj);
                if (val != null) {
                    return val.toString();
                }
            } catch (Exception ignored) {
                try {
                    java.lang.reflect.Method method = obj.getClass().getMethod("get" + propName.substring(0, 1).toUpperCase() + propName.substring(1));
                    Object val = method.invoke(obj);
                    if (val != null) {
                        return val.toString();
                    }
                } catch (Exception ignored2) {}
            }
        }
        return null;
    }

    private String resolveSpEL(String template, ProceedingJoinPoint pjp, Object result) {
        if (template == null || template.isBlank()) {
            return null;
        }
        if (!template.contains("#{")) {
            return template; // text thường, không cần parse
        }

        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        String[] paramNames = parameterNameDiscoverer.getParameterNames(method);
        Object[] args = pjp.getArgs();

        StandardEvaluationContext context = new StandardEvaluationContext();
        for (int i = 0; i < args.length; i++) {
            context.setVariable("p" + i, args[i]); // fallback theo vị trí: #p0, #p1...
            if (paramNames != null) {
                context.setVariable(paramNames[i], args[i]); // theo tên: #id
            }
        }
        context.setVariable("result", result);

        try {
            Expression expression = spelParser.parseExpression(template, TEMPLATE_CONTEXT);
            Object value = expression.getValue(context);
            return value != null ? value.toString() : null;
        } catch (Exception e) {
            log.warn("Không resolve được SpEL '{}': {}", template, e.getMessage());
            return template; // fallback: còn hơn mất trắng mô tả
        }
    }
}