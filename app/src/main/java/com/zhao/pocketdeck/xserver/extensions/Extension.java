package com.zhao.pocketdeck.xserver.extensions;

import com.zhao.pocketdeck.xconnector.XInputStream;
import com.zhao.pocketdeck.xconnector.XOutputStream;
import com.zhao.pocketdeck.xserver.XClient;
import com.zhao.pocketdeck.xserver.errors.XRequestError;

import java.io.IOException;

public interface Extension {
    String getName();

    byte getMajorOpcode();

    byte getFirstErrorId();

    byte getFirstEventId();

    void handleRequest(XClient client, XInputStream inputStream, XOutputStream outputStream) throws IOException, XRequestError;
}
