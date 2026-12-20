package app.motobro;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.IBinder;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

public class MixerService extends Service {
    public static final String ACTION_STOP = "app.motobro.action.STOP";
    private static final String CHANNEL_ID = "motobro_mixer";
    private static final int NOTIFICATION_ID = 41;

    private final IBinder binder = new LocalBinder();
    private final List<Channel> channels = new ArrayList<>();
    private AudioEngine engine;

    public class LocalBinder extends Binder {
        public MixerService getService() {
            return MixerService.this;
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        engine = new AudioEngine(this);
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopMixing();
            return START_NOT_STICKY;
        }
        startMixing();
        return START_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    public AudioEngine getEngine() {
        return engine;
    }

    public void setChannels(List<Channel> newChannels) {
        channels.clear();
        channels.addAll(newChannels);
        boolean wasRunning = engine.isRunning();
        engine.setChannels(channels);
        if (wasRunning) startForegroundNotification();
    }

    public List<Channel> getChannels() {
        return new ArrayList<>(channels);
    }

    public void startMixing() {
        startForegroundNotification();
        engine.setChannels(channels);
        engine.start();
    }

    public void stopMixing() {
        engine.stop();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    public boolean isRunning() {
        return engine.isRunning();
    }

    public List<String> getOutputDevices() {
        return engine.getOutputDevices();
    }

    public List<String> getInputDevices() {
        return engine.getInputDevices();
    }

    private void startForegroundNotification() {
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(getString(R.string.service_notification_title))
                .setContentText(getString(R.string.service_notification_text))
                .setOngoing(true)
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class),
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE))
                .build();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            int type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasMicrophone() &&
                    checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                type |= ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
            }
            startForeground(NOTIFICATION_ID, notification, type);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
    }

    private boolean hasMicrophone() {
        for (Channel channel : channels) {
            if (channel.type == Channel.Type.MICROPHONE) return true;
        }
        return false;
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                getString(R.string.app_name), NotificationManager.IMPORTANCE_LOW);
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager != null) manager.createNotificationChannel(channel);
    }

    @Override
    public void onDestroy() {
        if (engine != null) engine.stop();
        super.onDestroy();
    }
}
