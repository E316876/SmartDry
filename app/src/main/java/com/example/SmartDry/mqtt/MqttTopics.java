package com.example.SmartDry.mqtt;

public final class MqttTopics {
    private MqttTopics() {}
    public static final String TEMPERATURE = "smartdry/sensor/temperature";
    public static final String HUMIDITY = "smartdry/sensor/humidity";
    public static final String RAIN = "smartdry/sensor/rain";
    public static final String DISTANCE = "smartdry/sensor/distance";
    public static final String DEVICE_STATUS = "smartdry/device/status";
}
