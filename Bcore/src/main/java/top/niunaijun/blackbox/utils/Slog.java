

package top.niunaijun.blackbox.utils;

import android.util.Log;


public final class Slog {
     public static final int LOG_ID_SYSTEM = 3;

    private Slog() {
    }

    // Debug/verbose gated: unconditional debug logging in hook
    // hot paths (connectivity, package manager) is log-storm
    // overhead in every guest process. Enable per tag with
    // setprop log.tag.<TAG> DEBUG when diagnosing.
    public static int v(String tag, String msg) {
        return Log.isLoggable(tag, Log.VERBOSE)
                ? Log.println(Log.VERBOSE, tag, msg) : 0;
    }

    public static int v(String tag, String msg, Throwable tr) {
        return Log.println(Log.VERBOSE, tag,
                msg + '\n' + Log.getStackTraceString(tr));
    }

    
    public static int d(String tag, String msg) {
        return Log.isLoggable(tag, Log.DEBUG)
                ? Log.println(Log.DEBUG, tag, msg) : 0;
    }

    
    public static int d(String tag, String msg, Throwable tr) {
        return Log.isLoggable(tag, Log.DEBUG)
                ? Log.println(Log.DEBUG, tag,
                        msg + '\n' + Log.getStackTraceString(tr)) : 0;
    }

    
    public static int i(String tag, String msg) {
        return Log.println(Log.INFO, tag, msg);
    }

    public static int i(String tag, String msg, Throwable tr) {
        return Log.println(Log.INFO, tag,
                msg + '\n' + Log.getStackTraceString(tr));
    }

    
    public static int w(String tag, String msg) {
        return Log.println(Log.WARN, tag, msg);
    }

    
    public static int w(String tag, String msg, Throwable tr) {
        return Log.println(Log.WARN, tag,
                msg + '\n' + Log.getStackTraceString(tr));
    }

    public static int w(String tag, Throwable tr) {
        return Log.println(Log.WARN, tag, Log.getStackTraceString(tr));
    }

    
    public static int e(String tag, String msg) {
        return Log.println(Log.ERROR, tag, msg);
    }

    
    public static int e(String tag, String msg, Throwable tr) {
        return Log.println(Log.ERROR, tag,
                msg + '\n' + Log.getStackTraceString(tr));
    }

    public static int println(int priority, String tag, String msg) {
        return Log.println(priority, tag, msg);
    }
}

