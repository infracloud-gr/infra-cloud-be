package site.viosmash.infra.util.aspect.log;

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

import java.lang.reflect.Method;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class ActivityLogAspect {

    ApplicationContext applicationContext;

    Util util;

    HttpServletRequest request;

    SpelExpressionParser spelParser = new SpelExpressionParser();

    ParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    static TemplateParserContext TEMPLATE_CONTEXT = new TemplateParserContext(); // prefix "#{" suffix "}"

    @Transactional
    @Around("@annotation(logActivity)")
    public Object around(ProceedingJoinPoint pjp, LogActivity logActivity) throws Throwable {

        String userAgent = request.getHeader("User-Agent");
        var event = ActivityLogEvent.builder()
                .module(logActivity.module().getValue())
                .action(logActivity.action().getValue())
                .ipAddress(util.getIpAddress(request))
                .userAgent(userAgent)
                .browserName(util.resolveBrowser(userAgent))
                .osName(util.resolveOs(userAgent))
                .deviceType(util.resolveDeviceType(userAgent))
                .build();

        Object result = null;
        Throwable error = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable ex) {
            error = ex;
            throw ex;
        } finally {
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

            applicationContext.publishEvent(event);
            ActivityLogContext.clear();
        }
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