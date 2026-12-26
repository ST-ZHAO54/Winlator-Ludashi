package com.zhao.pocketdeck.core;

import com.zhao.pocketdeck.math.Mathf;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Locale;

public class WineRegistryEditor implements Closeable {
    private final File file;
    private final StringBuilder content = new StringBuilder();
    private boolean modified = false;
    private boolean createKeyIfNotExist = true;
    private int lastParentKeyPosition = 0;
    private String lastParentKey = "";

    public static class Location {
        public final int offset;
        public final int start;
        public final int end;

        public Location(int offset, int start, int end) {
            this.offset = offset;
            this.start = start;
            this.end = end;
        }

        public int length() {
            return end - start;
        }
    }

    public WineRegistryEditor(File file) {
        this.file = file;
        if (file.isFile()) {
            try (BufferedReader reader = new BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(file), java.nio.charset.StandardCharsets.UTF_8), StreamUtils.BUFFER_SIZE)) {
                char[] buffer = new char[StreamUtils.BUFFER_SIZE];
                int read;
                boolean prevCR = false;
                while ((read = reader.read(buffer)) != -1) {
                    for (int i = 0; i < read; i++) {
                        char c = buffer[i];
                        if (c == '\r') {
                            content.append('\n');
                            prevCR = true;
                        } else if (c == '\n' && prevCR) {
                            prevCR = false;
                        } else {
                            prevCR = false;
                            content.append(c);
                        }
                    }
                }
            } catch (IOException ignored) {
            }
        }
    }

    private static String escape(String str) {
        return str.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String unescape(String str) {
        return str.replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static boolean lineHasName(String line) {
        int index;
        return (index = line.indexOf('"')) != -1 &&
                (index = line.indexOf('"', index + 1)) != -1 &&
                line.indexOf('=', index + 1) != -1;
    }

    @Override
    public void close() {
        if (!modified) return;
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File tempFile = FileUtils.createTempFile(parent, FileUtils.getBasename(file.getPath()));
        boolean success = false;
        try (BufferedWriter writer = new BufferedWriter(new java.io.OutputStreamWriter(
                new java.io.FileOutputStream(tempFile), java.nio.charset.StandardCharsets.UTF_8), StreamUtils.BUFFER_SIZE)) {
            writer.write(content.toString());
            success = true;
        } catch (IOException ignored) {
        }
        if (success) {
            if (!tempFile.renameTo(file)) {
                FileUtils.copy(tempFile, file);
                tempFile.delete();
            }
        } else {
            tempFile.delete();
        }
    }

    private void resetLastParentKeyPositionIfNeed(String newKey) {
        int lastIndex = newKey.lastIndexOf("\\");
        if (lastIndex == -1) {
            lastParentKeyPosition = 0;
            lastParentKey = "";
            return;
        }

        String parentKey = newKey.substring(0, lastIndex);
        if (!parentKey.equals(lastParentKey)) lastParentKeyPosition = 0;
        lastParentKey = parentKey;
    }

    public void setCreateKeyIfNotExist(boolean createKeyIfNotExist) {
        this.createKeyIfNotExist = createKeyIfNotExist;
    }

    private Location createKey(String key) {
        lastParentKeyPosition = 0;
        Location location = getParentKeyLocation(key);
        int insertPos = location != null ? Math.min(content.length(), location.end + 1) : content.length();

        long ticks1601To1970 = 86400L * (369 * 365 + 89) * 10000000;
        long currentTime = System.currentTimeMillis() + ticks1601To1970;
        String entry = "\n[" + escape(key) + "] " + ((currentTime - ticks1601To1970) / 1000) +
                String.format(Locale.ENGLISH, "\n#time=%x%08x", currentTime >> 32, (int) currentTime) + "\n";
        content.insert(insertPos, entry);
        modified = true;
        int endPos = insertPos + entry.length() - 1;
        return new Location(insertPos, endPos, endPos);
    }

    public String getStringValue(String key, String name) {
        return getStringValue(key, name, null);
    }

    public String getStringValue(String key, String name, String fallback) {
        String value = getRawValue(key, name);
        return value != null && value.length() >= 2 ? value.substring(1, value.length() - 1) : fallback;
    }

    public void setStringValue(String key, String name, String value) {
        setRawValue(key, name, value != null ? "\"" + escape(value) + "\"" : "\"\"");
    }

    public Integer getDwordValue(String key, String name) {
        return getDwordValue(key, name, null);
    }

    public Integer getDwordValue(String key, String name, Integer fallback) {
        String value = getRawValue(key, name);
        if (value == null || value.length() <= 6 || !value.startsWith("dword:")) return fallback;
        try {
            return (int) Long.parseLong(value.substring(6).trim(), 16);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    public void setDwordValue(String key, String name, int value) {
        setRawValue(key, name, "dword:" + String.format(Locale.ENGLISH, "%08x", value));
    }

    public void setHexValue(String key, String name, String value) {
        int start = (int) Mathf.roundTo(name.length(), 2) + 7;
        StringBuilder lines = new StringBuilder();
        for (int i = 0, j = start; i < value.length(); i++) {
            if (i > 0 && (i % 2) == 0) lines.append(",");
            if (j++ > 56) {
                lines.append("\\\n  ");
                j = 8;
            }
            lines.append(value.charAt(i));
        }
        setRawValue(key, name, "hex:" + lines);
    }

    public void setHexValue(String key, String name, byte[] bytes) {
        StringBuilder data = new StringBuilder();
        for (byte b : bytes)
            data.append(String.format(Locale.ENGLISH, "%02x", Byte.toUnsignedInt(b)));
        setHexValue(key, name, data.toString());
    }

    private String getRawValue(String key, String name) {
        lastParentKeyPosition = 0;
        Location keyLocation = getKeyLocation(key);
        if (keyLocation == null) return null;

        Location valueLocation = getValueLocation(keyLocation, name);
        if (valueLocation == null) return null;
        return unescape(content.substring(valueLocation.start, valueLocation.end));
    }

    private void setRawValue(String key, String name, String value) {
        resetLastParentKeyPositionIfNeed(key);

        Location keyLocation = getKeyLocation(key);
        if (keyLocation == null) {
            if (createKeyIfNotExist) {
                keyLocation = createKey(key);
            } else return;
        }

        Location valueLocation = getValueLocation(keyLocation, name);
        if (valueLocation != null) {
            if (valueLocation.length() == value.length() &&
                    content.substring(valueLocation.start, valueLocation.end).equals(value)) {
                return;
            }
            content.replace(valueLocation.start, valueLocation.end, value);
        } else {
            String inserted = "\n" + (name != null ? "\"" + escape(name) + "\"" : "@") + "=" + value;
            content.insert(Math.min(content.length(), Math.max(0, keyLocation.end)), inserted);
        }
        modified = true;
    }

    public void removeValue(String key, String name) {
        lastParentKeyPosition = 0;
        Location keyLocation = getKeyLocation(key);
        if (keyLocation == null) return;

        Location valueLocation = getValueLocation(keyLocation, name);
        if (valueLocation == null) return;
        removeRegion(valueLocation);
    }

    public boolean removeKey(String key) {
        return removeKey(key, false);
    }

    public boolean removeKey(String key, boolean removeTree) {
        lastParentKeyPosition = 0;
        boolean removed = false;
        if (removeTree) {
            Location location;
            while ((location = getKeyLocation(key, true)) != null) {
                if (removeRegion(location)) removed = true;
            }
        } else {
            Location location = getKeyLocation(key, false);
            if (location != null && removeRegion(location)) removed = true;
        }
        return removed;
    }

    private boolean removeRegion(Location location) {
        int delStart = Math.max(0, location.offset);
        boolean skipLine = delStart > 0 && delStart < content.length() && content.charAt(delStart) == '\n'
                && delStart > 0 && content.charAt(delStart - 1) == '\n';
        int delEnd = Math.min(content.length(), location.end + (skipLine ? 1 : 0));
        if (delEnd <= delStart) return false;
        content.delete(delStart, delEnd);
        modified = true;
        return true;
    }

    private Location getKeyLocation(String key) {
        return getKeyLocation(key, false);
    }

    private Location getKeyLocation(String key, boolean keyAsPrefix) {
        int lastIndex = key.lastIndexOf("\\");
        String parentKey = lastParentKeyPosition == 0 && lastIndex != -1 ? "[" + escape(key.substring(0, lastIndex)) : null;

        int pos = Math.min(Math.max(0, lastParentKeyPosition), content.length());
        String keyHeader = "[" + escape(key) + (!keyAsPrefix ? "]" : "");
        int totalLength = content.length();
        int start = -1;
        int end = -1;
        int emptyLines = 0;
        int offset = 0;

        while (pos < totalLength) {
            int nl = content.indexOf("\n", pos);
            int lineEnd = nl == -1 ? totalLength : nl;
            int lineLen = lineEnd - pos;

            if (start == -1) {
                if (parentKey != null && lineLen >= parentKey.length() && startsWithAt(pos, lineEnd, parentKey)) {
                    lastParentKeyPosition = pos;
                    parentKey = null;
                }

                if (parentKey == null && lineLen >= keyHeader.length() && startsWithAt(pos, lineEnd, keyHeader)) {
                    offset = pos - 1;
                    start = lineEnd + 1;
                }
            } else {
                if (lineLen > 0 && content.charAt(pos) == '[') {
                    end = Math.max(start, pos - emptyLines - 1);
                    break;
                } else {
                    emptyLines = lineLen == 0 ? emptyLines + 1 : 0;
                }
            }

            if (nl == -1) break;
            pos = nl + 1;
        }

        if (start == -1) return null;
        if (end == -1) {
            int tail = totalLength;
            while (tail > start && content.charAt(tail - 1) == '\n') tail--;
            end = Math.max(start, tail);
        }
        return new Location(offset, Math.min(start, totalLength), Math.min(end, totalLength));
    }

    private boolean startsWithAt(int pos, int lineEnd, String prefix) {
        int len = prefix.length();
        if (lineEnd - pos < len) return false;
        for (int i = 0; i < len; i++) {
            if (content.charAt(pos + i) != prefix.charAt(i)) return false;
        }
        return true;
    }

    private Location getParentKeyLocation(String key) {
        String[] parts = key.split("\\\\");
        ArrayList<String> stack = new ArrayList<>(Arrays.asList(parts).subList(0, parts.length - 1));

        while (!stack.isEmpty()) {
            String currentKey = String.join("\\", stack);
            Location location = getKeyLocation(currentKey, true);
            if (location != null) return location;
            stack.remove(stack.size() - 1);
        }

        return null;
    }

    private Location getValueLocation(Location keyLocation, String name) {
        if (keyLocation.start >= keyLocation.end) return null;
        String prefix = name != null ? "\"" + escape(name) + "\"=" : "@=";
        int pos = keyLocation.start;
        int limit = Math.min(keyLocation.end, content.length());
        int start = -1;
        int end = -1;
        int offset = 0;

        while (pos < limit) {
            int nl = content.indexOf("\n", pos);
            int lineEnd = (nl == -1 || nl > limit) ? limit : nl;
            int lineLen = lineEnd - pos;

            if (start == -1) {
                if (startsWithAt(pos, lineEnd, prefix)) {
                    offset = pos - 1;
                    start = pos + prefix.length();
                }
            } else {
                if (lineLen == 0 || lineHasName(content.substring(pos, lineEnd))) {
                    end = pos - 1;
                    break;
                }
            }

            if (nl == -1 || nl >= limit) break;
            pos = nl + 1;
        }

        if (start == -1) return null;
        if (end == -1) end = limit;
        if (end < start) end = start;
        return new Location(offset, start, end);
    }

    public void importReg(String regFile) {
        try {
            JSONObject jobj = new JSONObject(regFile);
            Iterator<String> iterator = jobj.keys();
            while (iterator.hasNext()) {
                String key = iterator.next();
                JSONArray entries = jobj.getJSONArray(key);
                for (int i = 0; i < entries.length(); i++) {
                    JSONObject entry = entries.getJSONObject(i);
                    String type = entry.getString("type");
                    String name = (entry.getString("name").isEmpty()) ? null : entry.getString("name");
                    String value = entry.getString("value");
                    switch (type) {
                        case "String":
                            setStringValue(key, name, value);
                            break;
                        case "Dword":
                            setDwordValue(key, name, Integer.parseInt(value));
                            break;
                        default:
                            break;
                    }
                }
            }
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }
}
