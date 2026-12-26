package com.zhao.pocketdeck.xenvironment.components;

import com.zhao.pocketdeck.sysvshm.SysVSHMConnectionHandler;
import com.zhao.pocketdeck.sysvshm.SysVSHMRequestHandler;
import com.zhao.pocketdeck.sysvshm.SysVSharedMemory;
import com.zhao.pocketdeck.xconnector.UnixSocketConfig;
import com.zhao.pocketdeck.xconnector.XConnectorEpoll;
import com.zhao.pocketdeck.xenvironment.EnvironmentComponent;
import com.zhao.pocketdeck.xserver.SHMSegmentManager;
import com.zhao.pocketdeck.xserver.XServer;

public class SysVSharedMemoryComponent extends EnvironmentComponent {
    private XConnectorEpoll connector;
    public final UnixSocketConfig socketConfig;
    private SysVSharedMemory sysVSharedMemory;
    private final XServer xServer;

    public SysVSharedMemoryComponent(XServer xServer, UnixSocketConfig socketConfig) {
        this.xServer = xServer;
        this.socketConfig = socketConfig;
    }

    @Override
    public void start() {
        if (connector != null) return;
        sysVSharedMemory = new SysVSharedMemory();
        connector = new XConnectorEpoll(socketConfig, new SysVSHMConnectionHandler(sysVSharedMemory), new SysVSHMRequestHandler());
        connector.start();

        xServer.setSHMSegmentManager(new SHMSegmentManager(sysVSharedMemory));
    }

    @Override
    public void stop() {
        if (connector != null) {
            connector.destroy();
            connector = null;
        }

        sysVSharedMemory.deleteAll();
    }
}
