package app.exteraless.plugins;

import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;

import com.chaquo.python.PyProxy;
import com.chaquo.python.Python;

import org.telegram.messenger.FileLog;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;

/**
 * Drops Python listener proxies from a View tree when a plugin is unloaded, so
 * the Python objects behind them can be collected.
 *
 * <p>The framework fields used here are hidden API. Instead of pulling in
 * HiddenApiBypass (not available in this tree) we use plain reflection and
 * disable ourselves for the rest of the process on the first failure: on
 * Android 9+ the fields may simply be unreachable, which is not an error worth
 * retrying on every unload.
 */
public final class PluginViewProxies {

    private static final String[] LISTENER_FIELDS = {"mOnClickListener", "mOnLongClickListener", "mOnTouchListener"};
    private static final String[] OPTIONAL_LISTENER_FIELDS = {"mOnKeyListener", "mOnFocusChangeListener",
            "mOnGenericMotionListener", "mOnDragListener"};

    private static boolean prepared;
    private static boolean disabled;
    private static Field listenerInfoField;
    private static Field[] listenerFields;
    private static Field seekBarListenerField;

    private PluginViewProxies() {
    }

    public static void release(View root) {
        if (root == null || disabled || !Python.isStarted() || !prepare()) {
            return;
        }
        ArrayDeque<View> pending = new ArrayDeque<>();
        pending.add(root);
        try {
            while (!pending.isEmpty()) {
                View view = pending.poll();
                Object info = listenerInfoField.get(view);
                if (info != null) {
                    for (Field field : listenerFields) {
                        if (isPluginProxy(field.get(info))) {
                            field.set(info, null);
                        }
                    }
                }
                if (seekBarListenerField != null && view instanceof SeekBar
                        && isPluginProxy(seekBarListenerField.get(view))) {
                    seekBarListenerField.set(view, null);
                }
                if (view instanceof ViewGroup) {
                    ViewGroup group = (ViewGroup) view;
                    for (int i = 0; i < group.getChildCount(); i++) {
                        View child = group.getChildAt(i);
                        if (child != null) {
                            pending.add(child);
                        }
                    }
                }
            }
        } catch (Throwable t) {
            disabled = true;
            FileLog.e("PluginViewProxies: cannot release Python listeners", t);
        }
    }

    private static boolean prepare() {
        if (prepared) {
            return listenerFields != null;
        }
        prepared = true;
        try {
            Class<?> infoClass = Class.forName("android.view.View$ListenerInfo");
            Field info = find(View.class, "mListenerInfo");
            ArrayList<Field> fields = new ArrayList<>();
            for (String name : LISTENER_FIELDS) {
                fields.add(find(infoClass, name));
            }
            for (String name : OPTIONAL_LISTENER_FIELDS) {
                Field field = findOptional(infoClass, name);
                if (field != null) {
                    fields.add(field);
                }
            }
            seekBarListenerField = findOptional(SeekBar.class, "mOnSeekBarChangeListener");
            listenerInfoField = info;
            listenerFields = fields.toArray(new Field[0]);
            return true;
        } catch (Throwable t) {
            disabled = true;
            FileLog.e("PluginViewProxies: hidden View fields are not reachable", t);
            return false;
        }
    }

    private static boolean isPluginProxy(Object listener) {
        return listener instanceof PyProxy;
    }

    private static Field findOptional(Class<?> owner, String name) {
        try {
            return find(owner, name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Field find(Class<?> owner, String name) throws NoSuchFieldException {
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // The field may be declared by a superclass (e.g. SeekBar's listener lives in AbsSeekBar).
            }
        }
        throw new NoSuchFieldException(owner.getName() + "." + name);
    }
}
