package site.viosmash.infra.util.aspect.log;

public class ActivityLogContext {

    private static final ThreadLocal<String> DESCRIPTION = new ThreadLocal<>();

    public static void setDescription(String description) {
        DESCRIPTION.set(description);
    }

    public static String getDescription() {
        return DESCRIPTION.get();
    }

    public static void clear() {
        DESCRIPTION.remove();
    }
}