package com.zhao.pocketdeck.xserver.extensions;

import android.util.SparseArray;

import com.zhao.pocketdeck.xconnector.XInputStream;
import com.zhao.pocketdeck.xconnector.XOutputStream;
import com.zhao.pocketdeck.xserver.Pixmap;
import com.zhao.pocketdeck.xserver.Window;
import com.zhao.pocketdeck.xserver.XClient;
import com.zhao.pocketdeck.xserver.XResource;
import com.zhao.pocketdeck.xserver.XResourceManager;
import com.zhao.pocketdeck.xserver.XServer;
import com.zhao.pocketdeck.xserver.errors.BadFence;
import com.zhao.pocketdeck.xserver.errors.BadIdChoice;
import com.zhao.pocketdeck.xserver.errors.BadImplementation;
import com.zhao.pocketdeck.xserver.errors.BadMatch;
import com.zhao.pocketdeck.xserver.errors.XRequestError;

import java.io.IOException;

public class SyncExtension implements Extension, XResourceManager.OnResourceLifecycleListener {
    public static final byte MAJOR_OPCODE = -104;
    private final SparseArray<SyncFence> fences = new SparseArray<SyncFence>();
    private XServer xserver;

    private static abstract class ClientOpcodes {
        private static final byte CREATE_FENCE = 14;
        private static final byte TRIGGER_FENCE = 15;
        private static final byte RESET_FENCE = 16;
        private static final byte DESTROY_FENCE = 17;
        private static final byte AWAIT_FENCE = 19;
    }
    
    private class SyncFence {
        int fenceId;
        int drawableId;
        boolean triggered;
    }
    
    public SyncExtension(XServer xserver) {
        this.xserver = xserver;
        this.xserver.pixmapManager.addOnResourceLifecycleListener(this);
        this.xserver.windowManager.addOnResourceLifecycleListener(this);
    }

    @Override
    public String getName() {
        return "SYNC";
    }

    @Override
    public byte getMajorOpcode() {
        return MAJOR_OPCODE;
    }

    @Override
    public byte getFirstErrorId() {
        return Byte.MIN_VALUE;
    }

    @Override
    public byte getFirstEventId() {
        return 0;
    }

    public void setTriggered(int id) {
        synchronized (fences) {
            if (fences.indexOfKey(id) >= 0) {
                SyncFence fence = fences.get(id);
                fence.triggered = true;
                fences.notifyAll();
            }
        }
    }

    private void createFence(XClient client, XInputStream inputStream, XOutputStream outputStream) throws IOException, XRequestError {
        synchronized (fences) {
            int drawableId = inputStream.readInt();
            int id = inputStream.readInt();

            if (fences.indexOfKey(id) >= 0) throw new BadIdChoice(id);

            boolean initiallyTriggered = inputStream.readByte() == 1;
            inputStream.skip(3);
            
            SyncFence fence = new SyncFence();
            fence.drawableId = drawableId;
            fence.fenceId = id;
            fence.triggered = initiallyTriggered;
            fences.put(id, fence);
        }
    }

    private void triggerFence(XClient client, XInputStream inputStream, XOutputStream outputStream) throws IOException, XRequestError {
        synchronized (fences) {
            int id = inputStream.readInt();
            if (fences.indexOfKey(id) < 0) throw new BadFence(id);
            SyncFence fence = fences.get(id);
            fence.triggered = true;
            fences.notifyAll();
        }
    }

    private void resetFence(XClient client, XInputStream inputStream, XOutputStream outputStream) throws IOException, XRequestError {
        synchronized (fences) {
            int id = inputStream.readInt();
            if (fences.indexOfKey(id) < 0) throw new BadFence(id);

            SyncFence fence = fences.get(id);
            if (!fence.triggered) throw new BadMatch();
            
            fence.triggered = false;
        }
    }

    private void destroyFence(XClient client, XInputStream inputStream, XOutputStream outputStream) throws IOException, XRequestError {
        synchronized (fences) {
            int id = inputStream.readInt();
            if (fences.indexOfKey(id) < 0) throw new BadFence(id);
            fences.delete(id);
        }
    }

    private void awaitFence(XClient client, XInputStream inputStream, XOutputStream outputStream) throws IOException, XRequestError {
        synchronized (fences) {
            int length = client.getRemainingRequestLength();
            int[] ids = new int[length / 4];
            int i = 0;

            while (length != 0) {
                ids[i++] = inputStream.readInt();
                length -= 4;
            }

            boolean anyTriggered = false;
            do {
                for (int id : ids) {
                    if (fences.indexOfKey(id) < 0) throw new BadFence(id);
                    SyncFence fence = fences.get(id);
                    anyTriggered = fence.triggered;
                    if (anyTriggered) break;
                }
                if (!anyTriggered) {
                    try {
                        fences.wait();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    }
                }
            }
            while (!anyTriggered);
        }
    }
    
    @Override
    public void onFreeResource(XResource resource) {
        synchronized (fences) {
            if (resource instanceof Pixmap) {
                Pixmap pixmap = (Pixmap) resource;
                for (int i = fences.size() - 1; i >= 0; i--) {
                    int key = fences.keyAt(i);
                    SyncFence fence = fences.get(key);
                    if (fence.drawableId == pixmap.id)
                        fences.removeAt(i);
                }
            } else if (resource instanceof Window) {
                Window window = (Window) resource;
                for (int i = fences.size() - 1; i >= 0; i--) {
                    int key = fences.keyAt(i);
                    SyncFence fence = fences.get(key);
                    if (fence.drawableId == window.id)
                        fences.removeAt(i);
                }
            }
            fences.notifyAll();
        }
    }

    @Override
    public void handleRequest(XClient client, XInputStream inputStream, XOutputStream outputStream) throws IOException, XRequestError {
        int opcode = client.getRequestData();
        switch (opcode) {
            case ClientOpcodes.CREATE_FENCE :
                createFence(client, inputStream, outputStream);
                break;
            case ClientOpcodes.TRIGGER_FENCE:
                triggerFence(client, inputStream, outputStream);
                break;
            case ClientOpcodes.RESET_FENCE:
                resetFence(client, inputStream, outputStream);
                break;
            case ClientOpcodes.DESTROY_FENCE:
                destroyFence(client, inputStream, outputStream);
                break;
            case ClientOpcodes.AWAIT_FENCE:
                awaitFence(client, inputStream, outputStream);
                break;
            default:
                throw new BadImplementation();
        }
    }
}
