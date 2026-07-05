package site.viosmash.infra.util.aspect.log;

import site.viosmash.infra.util.enums.Action;
import site.viosmash.infra.util.enums.Module;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface LogActivity {

    Module module();

    Action action();

    String description() default "";
}