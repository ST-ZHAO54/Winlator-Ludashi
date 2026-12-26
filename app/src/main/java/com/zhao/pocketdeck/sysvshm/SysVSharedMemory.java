package com.zhao.pocketdeck.sysvshm;

import android.os.SharedMemory;
import android.system.ErrnoException;
import android.util.SparseArray;

import com.zhao.pocketdeck.xconnector.XConnectorEpoll;

import dalvik.annotation.optimization.FastNative;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;

public class SysVSharedMemory {
    private final SparseArray<SHMemory> shmemories = new SparseArray<>();
    private int maxSHMemoryId = 0;

    static {
        System.loadLibrary("winlator");
    }

    private static class SHMemory {
        private int fd;
        private long size;
        private ByteBuffer data;
        private SharedMemory sharedMemory;
    }

    public int getFd(int shmid) {
        synchronized (shmemories) {
            SHMemory shmemory = shmemories.get(shmid);
            return shmemory != null ? shmemory.fd : -1;
        }
    }

    public int get(long size) {
        synchronized (shmemories) {
            int index = shmemories.size();
            int fd = -1;
            SharedMemory retained = null;
            if (size > 0 && size <= Integer.MAX_VALUE) {
                fd = createMemoryFd("sysvshm-"+index, (int)size);
            }
            if (fd < 0) fd = ashmemCreateRegion(index, size);
            if (fd < 0 && size > 0 && size <= Integer.MAX_VALUE) {
                retained = createSharedMemoryObject("sysvshm-"+index, (int)size);
                if (retained != null) {
                    fd = getSharedMemoryFd(retained);
                    if (fd < 0) {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                            retained.close();
                        }
                        retained = null;
                    }
                }
            }
            if (fd < 0) return -1;

            SHMemory shmemory = new SHMemory();
            int id = ++maxSHMemoryId;
            shmemory.fd = fd;
            shmemory.size = size;
            shmemory.sharedMemory = retained;
            shmemories.put(id, shmemory);
            return id;
        }
    }

    public void delete(int shmid) {
        synchronized (shmemories) {
            SHMemory shmemory = shmemories.get(shmid);
            if (shmemory != null) {
                if (shmemory.data != null) {
                    unmapSHMSegment(shmemory.data, shmemory.size);
                    shmemory.data = null;
                }
                if (shmemory.sharedMemory != null) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                        shmemory.sharedMemory.close();
                    }
                    shmemory.sharedMemory = null;
                    shmemory.fd = -1;
                } else if (shmemory.fd != -1) {
                    XConnectorEpoll.closeFd(shmemory.fd);
                    shmemory.fd = -1;
                }
                shmemories.remove(shmid);
            }
        }
    }

    public void deleteAll() {
        synchronized (shmemories) {
            for (int i = shmemories.size() - 1; i >= 0; i--) delete(shmemories.keyAt(i));
        }
    }

    public ByteBuffer attach(int shmid) {
        synchronized (shmemories) {
            SHMemory shmemory = shmemories.get(shmid);
            if (shmemory != null) {
                if (shmemory.data == null) shmemory.data = mapSHMSegment(shmemory.fd, shmemory.size, 0, false);

                return shmemory.data;
            }
            else return null;
        }
    }

    public void detach(ByteBuffer data) {
        synchronized (shmemories) {
            for (int i = 0; i < shmemories.size(); i++) {
                SHMemory shmemory = shmemories.valueAt(i);
                if (shmemory.data == data) {
                    if (shmemory.data != null) {
                        unmapSHMSegment(shmemory.data, shmemory.size);
                        shmemory.data = null;
                    }
                    break;
                }
            }
        }
    }

    private static SharedMemory createSharedMemoryObject(String name, int size) {
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                return SharedMemory.create(name, size);
            }
        }
        catch (ErrnoException e) {}
        return null;
    }

    private static int getSharedMemoryFd(SharedMemory sharedMemory) {
        try {
            Method method = sharedMemory.getClass().getMethod("getFd");
            Object ret = method.invoke(sharedMemory);
            if (ret != null) return (int)ret;
        }
        catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException e) {}
        return -1;
    }

    @FastNative
    public static native int createMemoryFd(String name, int size);
    @FastNative
    private static native int ashmemCreateRegion(int index, long size);
    @FastNative
    public static native ByteBuffer mapSHMSegment(int fd, long size, int offset, boolean readonly);
    @FastNative
    public static native void unmapSHMSegment(ByteBuffer data, long size);
}