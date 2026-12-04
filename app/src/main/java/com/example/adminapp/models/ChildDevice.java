package com.example.adminapp.models;

public class ChildDevice {
    private String deviceId;
    private String deviceName;
    private long lastSeen;
    private boolean linked;
    private boolean onlinePresence;

    public ChildDevice() {}

    public ChildDevice(String deviceId, String deviceName, long lastSeen, boolean linked) {
        this.deviceId = deviceId;
        this.deviceName = deviceName;
        this.lastSeen = lastSeen;
        this.linked = linked;
    }

    public String getDeviceId() { return deviceId; }
    public void setDeviceId(String deviceId) { this.deviceId = deviceId; }

    public String getDeviceName() { return deviceName != null ? deviceName : "Child Device"; }
    public void setDeviceName(String deviceName) { this.deviceName = deviceName; }

    public long getLastSeen() { return lastSeen; }
    public void setLastSeen(long lastSeen) { this.lastSeen = lastSeen; }

    public boolean isLinked() { return linked; }
    public void setLinked(boolean linked) { this.linked = linked; }

    public boolean isOnlinePresence() { return onlinePresence; }
    public void setOnlinePresence(boolean onlinePresence) { this.onlinePresence = onlinePresence; }

    // Online if Firebase presence is connected OR seen within last 6 minutes
    public boolean isOnline() {
        long age = System.currentTimeMillis() - lastSeen;
        if (onlinePresence && (lastSeen == 0 || age < 30 * 60 * 1000L)) {
            return true;
        }
        return lastSeen > 0 && age < 6 * 60 * 1000L;
    }
}
