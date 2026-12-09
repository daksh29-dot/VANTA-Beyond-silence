package com.dakshdeep.bravemusic.media;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.text.TextUtils;

import androidx.annotation.NonNull;

public class MediaAccessService extends NotificationListenerService {

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        MediaSessionRepository.getInstance(getApplicationContext()).refreshSessions();
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        MediaSessionRepository.getInstance(getApplicationContext()).onPermissionRevoked();
    }

    public static ComponentName getComponentName(@NonNull Context context) {
        return new ComponentName(context.getApplicationContext(), MediaAccessService.class);
    }

    public static boolean isNotificationAccessEnabled(@NonNull Context context) {
        String pkgName = context.getPackageName();
        final String flat = Settings.Secure.getString(
                context.getContentResolver(),
                "enabled_notification_listeners"
        );
        if (!TextUtils.isEmpty(flat)) {
            final String[] names = flat.split(":");
            for (String name : names) {
                final ComponentName cn = ComponentName.unflattenFromString(name);
                if (cn != null && TextUtils.equals(pkgName, cn.getPackageName())) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void openNotificationListenerSettings(@NonNull Context context) {
        Intent intent = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(intent);
    }
}
