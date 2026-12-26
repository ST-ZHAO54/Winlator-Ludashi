package com.zhao.pocketdeck.xserver.events;

import com.zhao.pocketdeck.xserver.Bitmask;
import com.zhao.pocketdeck.xserver.Window;

public class ButtonPress extends InputDeviceEvent {
    public ButtonPress(byte detail, Window root, Window event, Window child, short rootX, short rootY, short eventX, short eventY, Bitmask state) {
        super(4, detail, root, event, child, rootX, rootY, eventX, eventY, state);
    }
}
