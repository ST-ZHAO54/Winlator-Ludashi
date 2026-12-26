package com.zhao.pocketdeck.xserver.events;

import com.zhao.pocketdeck.xserver.Bitmask;
import com.zhao.pocketdeck.xserver.Window;

public class KeyRelease extends InputDeviceEvent {
    public KeyRelease(byte keycode, Window root, Window event, Window child, short rootX, short rootY, short eventX, short eventY, Bitmask state) {
        super(3, keycode, root, event, child, rootX, rootY, eventX, eventY, state);
    }
}
