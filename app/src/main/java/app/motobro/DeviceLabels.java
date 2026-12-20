package app.motobro;

import android.content.Context;
import android.media.AudioDeviceInfo;
import android.os.Build;

final class DeviceLabels {
    private DeviceLabels() {
    }

    static String label(Context context, AudioDeviceInfo device) {
        return name(context, device) + " · " + type(context, device.getType());
    }

    static String name(Context context, AudioDeviceInfo device) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            CharSequence name = device.getProductName();
            if (name != null && name.length() > 0) return name.toString();
        }
        return context.getString(R.string.device_unknown);
    }

    static String type(Context context, int type) {
        switch (type) {
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
                return context.getString(R.string.device_bluetooth);
            case AudioDeviceInfo.TYPE_BLUETOOTH_SCO:
                return context.getString(R.string.device_bluetooth_call);
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES:
                return context.getString(R.string.device_wired_headphones);
            case AudioDeviceInfo.TYPE_WIRED_HEADSET:
                return context.getString(R.string.device_wired_headset);
            case AudioDeviceInfo.TYPE_USB_HEADSET:
            case AudioDeviceInfo.TYPE_USB_DEVICE:
            case AudioDeviceInfo.TYPE_USB_ACCESSORY:
                return context.getString(R.string.device_usb);
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:
                return context.getString(R.string.device_speaker);
            case AudioDeviceInfo.TYPE_BUILTIN_MIC:
                return context.getString(R.string.device_microphone);
            case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE:
                return context.getString(R.string.device_earpiece);
            default:
                return context.getString(R.string.device_unknown);
        }
    }
}
