package com.zhao.pocketdeck.contentdialog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;

import com.zhao.pocketdeck.R;
import com.zhao.pocketdeck.core.AppUtils;
import com.zhao.pocketdeck.core.Callback;
import com.zhao.pocketdeck.core.UnitUtils;
import com.zhao.pocketdeck.widget.LogView;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;

public class DebugDialog extends ContentDialog implements Callback<String> {
    private final LogView logView;
    private android.app.Activity hostActivity;
    private static boolean paused = false;
    private BufferedWriter writer;
    private final com.zhao.pocketdeck.ui.DebugLogState composeState = new com.zhao.pocketdeck.ui.DebugLogState();
    private View composeOverlay;
    @Override public void show() {
        if (composeOverlay != null) return;
        android.app.Activity activity = hostActivity;
        composeOverlay = com.zhao.pocketdeck.ui.DebugLogDialogHost.show(activity, composeState, () -> composeOverlay = null);
    }
    @Override public void dismiss() {
        if (composeOverlay != null && composeOverlay.getParent() instanceof android.view.ViewGroup)
            ((android.view.ViewGroup) composeOverlay.getParent()).removeView(composeOverlay);
        composeOverlay = null;
        super.dismiss();
    }
    @Override public boolean isShowing() { return composeOverlay != null && composeOverlay.getParent() != null; }


    public DebugDialog(@NonNull Context context) {
        super(context, R.layout.debug_dialog);
        hostActivity = (android.app.Activity) context;
        setIcon(R.drawable.icon_debug);
        setTitle(context.getString(R.string.logs));
        logView = findViewById(R.id.LogView);
        
        logView.getLayoutParams().width = (int)UnitUtils.dpToPx(UnitUtils.pxToDp(AppUtils.getScreenWidth()) * 0.7f);

       // findViewById(R.id.BTCancel).setVisibility(View.GONE);

        LinearLayout llBottomBarPanel = findViewById(R.id.LLBottomBarPanel);
        llBottomBarPanel.setVisibility(View.VISIBLE);

        View toolbarView = LayoutInflater.from(context).inflate(R.layout.debug_toolbar, llBottomBarPanel, false);
        toolbarView.findViewById(R.id.BTClear).setOnClickListener((v) -> logView.clear());
        toolbarView.findViewById(R.id.BTPause).setOnClickListener((v) -> {
            setPaused(!paused);
            ((ImageButton)v).setImageResource(getPaused() ? R.drawable.icon_play : R.drawable.icon_pause);
        });
        llBottomBarPanel.addView(toolbarView);
        try {
            writer = new BufferedWriter(new FileWriter(logView.getLogFile(context)));
        }
        catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void call(final String line) {
        if (!getPaused()) new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> composeState.append(line));
        try {
            writer.write(line + "\n");
            writer.flush();
        }
        catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
    
    public static void setPaused(boolean cond) {
        paused = cond;
    }
    
    public static boolean getPaused() {
        return paused;
    }
}

