package com.zhao.pocketdeck.xserver.extensions;

import static com.zhao.pocketdeck.xserver.XClientRequestHandler.RESPONSE_CODE_SUCCESS;

import com.zhao.pocketdeck.xconnector.XInputStream;
import com.zhao.pocketdeck.xconnector.XOutputStream;
import com.zhao.pocketdeck.xconnector.XStreamLock;
import com.zhao.pocketdeck.xserver.Window;
import com.zhao.pocketdeck.xserver.XClient;
import com.zhao.pocketdeck.xserver.XResource;
import com.zhao.pocketdeck.xserver.XResourceManager;
import com.zhao.pocketdeck.xserver.XServer;
import com.zhao.pocketdeck.xserver.errors.BadAccess;
import com.zhao.pocketdeck.xserver.errors.BadImplementation;
import com.zhao.pocketdeck.xserver.errors.BadMatch;
import com.zhao.pocketdeck.xserver.errors.BadValue;
import com.zhao.pocketdeck.xserver.errors.BadWindow;
import com.zhao.pocketdeck.xserver.errors.XRequestError;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class XCompositeExtension implements Extension, XResourceManager.OnResourceLifecycleListener {
    public static final byte MAJOR_OPCODE = -108;

    private static final int UPDATE_AUTOMATIC = 0;
    private static final int UPDATE_MANUAL = 1;

    private static abstract class ClientOpcodes {
        private static final byte QUERY_VERSION = 0;
        private static final byte REDIRECT_WINDOW = 1;
        private static final byte UNREDIRECT_WINDOW = 3;
    }

    private static class Redirect {
        final XClient client;
        final Window window;
        final int updateType;

        Redirect(XClient client, Window window, int updateType) {
            this.client = client;
            this.window = window;
            this.updateType = updateType;
        }
    }

    private final XServer xServer;
    private final List<Redirect> redirects = new CopyOnWriteArrayList<>();

    public XCompositeExtension(XServer xServer) {
        this.xServer = xServer;
        xServer.windowManager.addOnResourceLifecycleListener(this);
    }

    @Override
    public String getName() {
        return "Composite";
    }

    @Override
    public byte getMajorOpcode() {
        return MAJOR_OPCODE;
    }

    @Override
    public byte getFirstErrorId() {
        return 0;
    }

    @Override
    public byte getFirstEventId() {
        return 0;
    }

    private static void queryVersion(XClient client, XInputStream inputStream,
                                     XOutputStream outputStream) throws IOException {
        inputStream.skip(client.getRemainingRequestLength());

        try (XStreamLock lock = outputStream.lock()) {
            outputStream.writeByte(RESPONSE_CODE_SUCCESS);
            outputStream.writeByte((byte)0);
            outputStream.writeShort(client.getSequenceNumber());
            outputStream.writeInt(0);
            outputStream.writeInt(0);
            outputStream.writeInt(1);
            outputStream.writePad(16);
        }
    }

    private void redirectWindow(XClient client, XInputStream inputStream)
            throws XRequestError {
        int windowId = inputStream.readInt();
        int updateType = inputStream.readUnsignedByte();
        inputStream.skip(3);

        if (updateType != UPDATE_AUTOMATIC && updateType != UPDATE_MANUAL) {
            throw new BadValue(updateType);
        }

        Window window = xServer.windowManager.getWindow(windowId);
        if (window == null) throw new BadWindow(windowId);
        if (window == xServer.windowManager.rootWindow || !window.isInputOutput()) {
            throw new BadMatch();
        }

        for (Redirect redirect : redirects) {
            if (redirect.client == client
                    && redirect.window == window
                    && redirect.updateType == updateType) {
                return;
            }

            if (updateType == UPDATE_MANUAL
                    && redirect.window == window
                    && redirect.updateType == UPDATE_MANUAL) {
                throw new BadAccess();
            }
        }

        redirects.add(new Redirect(client, window, updateType));
        setRedirectState(window, true);
    }

    private void unredirectWindow(XClient client, XInputStream inputStream)
            throws XRequestError {
        int windowId = inputStream.readInt();
        int updateType = inputStream.readUnsignedByte();
        inputStream.skip(3);

        if (updateType != UPDATE_AUTOMATIC && updateType != UPDATE_MANUAL) {
            throw new BadValue(updateType);
        }

        Window window = xServer.windowManager.getWindow(windowId);
        if (window == null) throw new BadWindow(windowId);

        boolean removed = redirects.removeIf(redirect ->
                redirect.client == client
                        && redirect.window == window
                        && redirect.updateType == updateType);
        if (!removed) throw new BadValue(windowId);
        if (!hasRedirect(window)) setRedirectState(window, false);
    }

    @Override
    public void handleRequest(XClient client, XInputStream inputStream,
                              XOutputStream outputStream)
            throws IOException, XRequestError {
        switch (client.getRequestData()) {
            case ClientOpcodes.QUERY_VERSION:
                queryVersion(client, inputStream, outputStream);
                break;
            case ClientOpcodes.REDIRECT_WINDOW:
                redirectWindow(client, inputStream);
                break;
            case ClientOpcodes.UNREDIRECT_WINDOW:
                unredirectWindow(client, inputStream);
                break;
            default:
                throw new BadImplementation();
        }
    }

    private boolean hasRedirect(Window window) {
        for (Redirect redirect : redirects) {
            if (redirect.window == window) return true;
        }
        return false;
    }

    private void setRedirectState(Window window, boolean redirected) {
        window.setCompositeRedirected(redirected);
        window.getContent().setOffscreen(redirected);
        xServer.getXServerView().nativeSetCompositeRedirected(window.id, redirected);
    }

    public void freeClientResources(XClient client) {
        List<Window> affectedWindows = new java.util.ArrayList<>();
        for (Redirect redirect : redirects) {
            if (redirect.client == client && !affectedWindows.contains(redirect.window)) {
                affectedWindows.add(redirect.window);
            }
        }

        redirects.removeIf(redirect -> redirect.client == client);
        for (Window window : affectedWindows) {
            if (!hasRedirect(window)) setRedirectState(window, false);
        }
    }

    @Override
    public void onFreeResource(XResource resource) {
        if (resource instanceof Window) {
            redirects.removeIf(redirect -> redirect.window == resource);
        }
    }
}
