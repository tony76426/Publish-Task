package tw.vera.nexus;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import java.util.Map;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.os.Build;
import java.util.UUID;

public final class VeraMessagingService extends FirebaseMessagingService {
    @Override public void onNewToken(String token) {
        PushEnrollment.refresh(this);
    }

    @Override public void onMessageReceived(RemoteMessage message) {
        Map<String, String> data = message.getData();
        if (!PushEnrollment.enabled(this) || MainActivity.loadLogin(this).isEmpty()) return;
        if ("vera_work_done".equals(data.get("type"))) {
            postWorkDone(data);
            return;
        }
        if (!"vera_call".equals(data.get("type"))) return;
        String event = data.get("event_id");
        long expiry;
        try {
            if (event == null || !UUID.fromString(event).toString().equals(event)) return;
            expiry = Long.parseLong(data.get("expires_at"));
        } catch (IllegalArgumentException ignored) {
            return;
        }
        long now = System.currentTimeMillis();
        if (expiry <= now || expiry - now > 60_000 || !PushEnrollment.remember(this, event, expiry)) return;
        String kind = "true".equals(data.get("test")) ? "remote-test" : "remote";
        PushEnrollment.report(this, event, "received");
        // The existing receiver enforces notification permissions and quiet hours.
        // Never retry a remote event locally after its expiry.
        ReminderReceiver.ring(this, kind, true, event);
    }
    private void postWorkDone(Map<String, String> data) {
        String id = data.get("job_id");
        try {
            if (id == null || !UUID.fromString(id).toString().equals(id)) return;
        } catch (IllegalArgumentException ignored) { return; }
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (manager == null || !manager.areNotificationsEnabled()) return;
        final String channel = "vera_work_updates_v1";
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel c = new NotificationChannel(channel,
                "VERA 工作進度", NotificationManager.IMPORTANCE_DEFAULT);
            c.setDescription("已確認完成的工作結果，不包含私人內容");
            c.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            manager.createNotificationChannel(c);
        }
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent tap = PendingIntent.getActivity(this, 0, open,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        boolean next = "true".equals(data.get("has_next"));
        Notification notice = new Notification.Builder(this, channel)
            .setSmallIcon(R.drawable.vera)
            .setContentTitle("VERA 工作已完成")
            .setContentText(next ? "成果已保存；還有下一項待辦等待確認" : "請開啟 VERA 工作台查看成果")
            .setContentIntent(tap).setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).build();
        manager.notify(2500 + (id.hashCode() & 0x7fff), notice);
    }

}
