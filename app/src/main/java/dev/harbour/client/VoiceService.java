package dev.harbour.client;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import java.lang.ref.WeakReference;

/** Keeps a user-approved microphone session visible to Android. Never handles audio data. */
public final class VoiceService extends Service {
    static final String START = "dev.harbour.client.VOICE";
    private static final String STOP = "dev.harbour.client.END";
    static final String SESSION = "session";
    private static final String CHANNEL = "voice";
    static WeakReference<MainActivity> owner = new WeakReference<>(null);
    private long active;

    @Override public IBinder onBind(Intent intent) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        MainActivity screen = owner.get();
        long session = intent == null ? 0 : intent.getLongExtra(SESSION, 0);
        if (screen == null || session == 0) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (STOP.equals(intent.getAction())) {
            if (session == active) {
                active = 0;
                screen.endVoice(session);
                stopSelf();
            } else if (active == 0) stopSelf();
            return START_NOT_STICKY;
        }
        if (!START.equals(intent.getAction()) || !screen.awaitingVoice(session)) {
            if (active == 0) stopSelf();
            return START_NOT_STICKY;
        }
        try {
            getSystemService(NotificationManager.class).createNotificationChannel(
                new NotificationChannel(CHANNEL, "Voice session", NotificationManager.IMPORTANCE_LOW));
            int immutable = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
            PendingIntent stop = PendingIntent.getService(this, (int)session,
                    new Intent(this, VoiceService.class).setAction(STOP).putExtra(SESSION, session), immutable);
            PendingIntent back = PendingIntent.getActivity(this, 1,
                    new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), immutable);
            Notification notification = new Notification.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_voice).setContentTitle("Harbour voice session")
                    .setContentText("Microphone access enabled for discord.com")
                    .setContentIntent(back).setOngoing(true).setOnlyAlertOnce(true)
                    .setCategory(Notification.CATEGORY_SERVICE)
                    .addAction(new Notification.Action.Builder(
                            android.graphics.drawable.Icon.createWithResource(this, R.drawable.ic_voice),
                            "End session", stop).build()).build();
            startForeground(72, notification);
            active = session;
            if (!screen.voiceReady(session)) {
                active = 0;
                stopSelf();
            }
        } catch (RuntimeException denied) {
            active = 0;
            screen.voiceFailed(session);
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() {
        long ended = active;
        active = 0;
        MainActivity screen = owner.get();
        if (screen != null && ended != 0) screen.endVoice(ended);
        super.onDestroy();
    }
}
