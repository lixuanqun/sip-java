package com.sip.gb28181;

/**
 * GB/T 28181-2016 {@code CmdType} values used in the MANSCDP envelope.
 *
 * <p>Each enum constant matches the literal token expected on the wire
 * (e.g. {@code "Catalog"}, {@code "Keepalive"}). When sent in XML, the
 * value is wrapped in a {@code <CmdType>...</CmdType>} element.</p>
 */
public enum GbCommand {

    /** Heartbeat — device → platform, periodic alive notification. */
    KEEPALIVE("Keepalive"),

    /** Catalog query (platform → device) and catalog response (device → platform). */
    CATALOG("Catalog"),

    /** Device basic info query / response. */
    DEVICE_INFO("DeviceInfo"),

    /** Device status query / response. */
    DEVICE_STATUS("DeviceStatus"),

    /** Device control (PTZ, recording, reboot, …). */
    DEVICE_CONTROL("DeviceControl"),

    /** Device configuration query / response. */
    DEVICE_CONFIG("DeviceConfig"),

    /** Alarm notification (device → platform). */
    ALARM("Alarm"),

    /** Mobile-position notification (subscribed location stream). */
    MOBILE_POSITION("MobilePosition"),

    /** Record history query / response. */
    RECORD_INFO("RecordInfo"),

    /** Broadcast invite (platform → device, voice broadcast). */
    BROADCAST("Broadcast");

    private final String wireName;

    GbCommand(String wireName) {
        this.wireName = wireName;
    }

    public String wireName() {
        return wireName;
    }

    public static GbCommand of(String wireName) {
        for (GbCommand c : values()) {
            if (c.wireName.equalsIgnoreCase(wireName)) {
                return c;
            }
        }
        throw new IllegalArgumentException("unknown GB28181 CmdType: '" + wireName + "'");
    }
}
