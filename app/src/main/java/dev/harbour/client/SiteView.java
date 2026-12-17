package dev.harbour.client;

import android.content.Context;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.webkit.WebView;

/**
 * Desktop layouts often put member and message actions behind the secondary
 * mouse button. An explicit one-shot tool maps a single physical tap to that
 * button. It never selects an item, looks up a member or runs page scripts.
 */
final class SiteView extends WebView {
    private final int slop;
    private final Runnable reset;
    private float startX, startY;
    private boolean armed, tracking, moved;
    SiteView(Context context, Runnable reset) {
        super(context);
        this.reset = reset;
        slop = ViewConfiguration.get(context).getScaledTouchSlop();
    }
    boolean armed() { return armed; }
    void arm(boolean enable) { armed = enable; tracking = false; reset.run(); }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!armed && !tracking) return super.onTouchEvent(event);
        int kind = event.getActionMasked();
        if (kind == MotionEvent.ACTION_DOWN) {
            tracking = true;
            moved = false;
            startX = event.getX();
            startY = event.getY();
        }
        if (event.getPointerCount() != 1 || Math.hypot(event.getX()-startX, event.getY()-startY) > slop)
            moved = true;
        if (kind == MotionEvent.ACTION_CANCEL) arm(false);
        if (kind == MotionEvent.ACTION_UP) {
            boolean click = tracking && !moved;
            arm(false);
            if (click) {
                mouse(event, MotionEvent.ACTION_DOWN, MotionEvent.BUTTON_SECONDARY);
                mouse(event, MotionEvent.ACTION_BUTTON_PRESS, MotionEvent.BUTTON_SECONDARY);
                mouse(event, MotionEvent.ACTION_BUTTON_RELEASE, 0);
                mouse(event, MotionEvent.ACTION_UP, 0);
            }
        }
        return true;
    }

    private void mouse(MotionEvent e, int action, int buttons) {
        MotionEvent.PointerProperties p = new MotionEvent.PointerProperties();
        p.id = 0;
        p.toolType = MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords coords = new MotionEvent.PointerCoords();
        coords.x = e.getX();
        coords.y = e.getY();
        coords.pressure = buttons == 0 ? 0 : 1;
        MotionEvent mouse = MotionEvent.obtain(e.getDownTime(), e.getEventTime(), action, 1,
                new MotionEvent.PointerProperties[]{p}, new MotionEvent.PointerCoords[]{coords},
                0, buttons, 1, 1, e.getDeviceId(), 0, InputDevice.SOURCE_MOUSE, 0);
        try {
            if (action == MotionEvent.ACTION_BUTTON_PRESS || action == MotionEvent.ACTION_BUTTON_RELEASE) {
                super.onGenericMotionEvent(mouse);
            } else super.onTouchEvent(mouse);
        } finally { mouse.recycle(); }
    }
}
