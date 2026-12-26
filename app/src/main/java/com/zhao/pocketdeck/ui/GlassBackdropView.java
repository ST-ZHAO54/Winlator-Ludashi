package com.zhao.pocketdeck.ui;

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
    private float cachedEffectRadius = -1f;
    private RenderEffect cachedEffect;
    private boolean dirty = true;
    private final ViewTreeObserver.OnPreDrawListener repaint = () -> {
        if (isShown() && radius > 0f && dirty) {
            dirty = false;
            postInvalidateOnAnimation();
        }
        return true;
    };
    private final ViewTreeObserver.OnScrollChangedListener onScrollChanged = () -> {
        if (isShown() && radius > 0f) {
            dirty = true;
            postInvalidateOnAnimation();
        }
    };
    private final View.OnLayoutChangeListener onSourceLayoutChange =
            (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (isShown() && radius > 0f) {
                    dirty = true;
                    postInvalidateOnAnimation();
                }
            };

    public GlassBackdropView(android.content.Context context) {
        this(context, null);
    }

    public GlassBackdropView(android.content.Context context, android.util.AttributeSet attrs) {
        super(context, attrs);
        setWillNotDraw(false);
    }

    public void setSource(View source) {
        if (this.source == source) return;
        if (this.source != null) {
            this.source.removeOnLayoutChangeListener(onSourceLayoutChange);
        }
        this.source = source;
        if (this.source != null && isAttachedToWindow()) {
            this.source.addOnLayoutChangeListener(onSourceLayoutChange);
        }
        dirty = true;
        invalidate();
    }

    public void setBlurRadius(float radius) {
        if (this.radius == radius) return;
        this.radius = radius;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (radius > 0f) {
                cachedEffect = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP);
                cachedEffectRadius = radius;
            } else {
                cachedEffect = null;
                cachedEffectRadius = -1f;
            }
        }
        dirty = true;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        ViewTreeObserver observer = getViewTreeObserver();
        observer.addOnPreDrawListener(repaint);
        observer.addOnScrollChangedListener(onScrollChanged);
        if (source != null) {
            source.addOnLayoutChangeListener(onSourceLayoutChange);
        }
        dirty = true;
    }

    @Override
    protected void onDetachedFromWindow() {
        ViewTreeObserver observer = getViewTreeObserver();
        if (observer.isAlive()) {
            observer.removeOnPreDrawListener(repaint);
            observer.removeOnScrollChangedListener(onScrollChanged);
        }
        if (source != null) {
            source.removeOnLayoutChangeListener(onSourceLayoutChange);
        }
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (cachedEffect == null || cachedEffectRadius != radius) {
                cachedEffect = RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP);
                cachedEffectRadius = radius;
            }
            node.setRenderEffect(cachedEffect);
        }
        canvas.drawRenderNode(node);
    }
}
