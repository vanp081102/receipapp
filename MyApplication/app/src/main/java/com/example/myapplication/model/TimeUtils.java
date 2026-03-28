package com.example.myapplication.model;

import java.util.concurrent.TimeUnit;

public class TimeUtils {
    public static String getTimeAgo(long timestamp) {
        long now = System.currentTimeMillis();
        long diff = now - timestamp;

        if (diff < 0) {
            return "Vừa xong";
        }

        long seconds = TimeUnit.MILLISECONDS.toSeconds(diff);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(diff);
        long hours = TimeUnit.MILLISECONDS.toHours(diff);
        long days = TimeUnit.MILLISECONDS.toDays(diff);

        if (seconds < 60) {
            return "Vừa xong";
        } else if (minutes < 60) {
            return minutes + "p";
        } else if (hours < 24) {
            return hours + "h";
        } else if (days < 7) {
            return days + "ng";
        } else {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault());
            return sdf.format(new java.util.Date(timestamp));
        }
    }
}
