package com.zhao.pocketdeck.xenvironment.components;

import com.zhao.pocketdeck.xenvironment.EnvironmentComponent;
import com.zhao.pocketdeck.xconnector.XConnectorEpoll;
import com.zhao.pocketdeck.xconnector.UnixSocketConfig;
import com.zhao.pocketdeck.xserver.XClientConnectionHandler;
import com.zhao.pocketdeck.xserver.XClientRequestHandler;
import com.zhao.pocketdeck.xserver.XServer;

public class XServerComponent extends EnvironmentComponent {
    private XConnectorEpoll connector;
    private final XServer xServer;
    private final UnixSocketConfig socketConfig;

    public XServerComponent(XServer xServer, UnixSocketConfig socketConfig) {
        this.xServer = xServer;
        this.socketConfig = socketConfig;
    }

    @Override
    public void start() {
        if (connector != null) return;
        connector = new XConnectorEpoll(socketConfig, new XClientConnectionHandler(xServer), new XClientRequestHandler());
        connector.setInitialInputBufferCapacity(4096);
        connector.setInitialOutputBufferCapacity(4096);
        connector.setCanReceiveAncillaryMessages(true);
        connector.start();
    }

    @Override
    public void stop() {
        if (connector != null) {
            connector.destroy();
            connector = null;
        }
    }

    public XServer getXServer() {
        return xServer;
    }
}
