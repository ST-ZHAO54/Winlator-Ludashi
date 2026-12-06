package com.winlator.cmod.ui;

import android.graphics.Canvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.os.Build;
import android.view.View;
import android.view.ViewTreeObserver;

/**
 * Draws a blurred copy of a sibling view (the page content) inside its own bounds, giving a bar a
 * real frosted-glass backdrop. API 31+ only; older devices simply get the bar's translucent tint.
 */
public final class GlassBackdropView extends View {
    private final RenderNode node = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? new RenderNode("glass") : null;
    private final int[] windowLocation = new int[2];
    private final int[] sourceLocation = new int[2];
    private View source;
    private float radius;
    private final ViewTreeObserver.OnPreDrawListener repaint = () -> {
        if (isShown() && radius > 0f) postInvalidateOnAnimation();
        return true;
    };

    public GlassBackdropView(android.content.Context context) {
        this(context, null);
    }

    public GlassBackdropView(android.content.Context context, android.util.AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
    }

    public void setSource(View source) {
        this.source = source;
        invalidate();
    }

    public void setBlurRadius(float radius) {
        this.radius = radius;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(repaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        ViewTreeObserver observer = getViewTreeObserver();
        if (observer.isAlive()) observer.removeOnPreDrawListener(repaint);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (node == null || source == null || radius <= 0 || getWidth() == 0 || getHeight() == 0) return;
        getLocationInWindow(windowLocation);
        source.getLocationInWindow(sourceLocation);
        int dx = sourceLocation[0] - windowLocation[0];
        int dy = sourceLocation[1] - windowLocation[1];

        node.setPosition(0, 0, getWidth(), getHeight());
        android.graphics.RecordingCanvas recording = node.beginRecording(getWidth(), getHeight());
        recording.translate(dx, dy);
        recording.clipRect(-dx, -dy, -dx + getWidth(), -dy + getHeight());
        source.draw(recording);
        node.endRecording();

        node.setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP));
        canvas.drawRenderNode(node);
    }
}
