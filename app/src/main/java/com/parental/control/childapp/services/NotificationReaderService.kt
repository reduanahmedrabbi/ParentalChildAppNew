package com.parental.control.childapp.services

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.google.firebase.database.FirebaseDatabase

class NotificationReaderService : NotificationListenerService() {

    private val databaseRef = FirebaseDatabase.getInstance().getReference("child_device/notifications")

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        
        if (sbn == null) return

        try {
            val packageName = sbn.packageName
            val extras = sbn.notification.extras
            val title = extras.getString("android.title") ?: "Unknown Title"
            val text = extras.getCharSequence("android.text")?.toString() ?: "No Content"
            val timestamp = sbn.postTime

            // সিস্টেম নোটিফিকেশন বা নিজেদের অ্যাপের নোটিফিকেশন ইগনোর করার জন্য
            if (packageName == "android" || packageName == com.parental.control.childapp) return

            // ডাটাবেসে পাঠানোর জন্য একটি ম্যাপ তৈরি
            val notificationData = hashMapOf(
                "appName" to packageName,
                "title" to title,
                "message" to text,
                "time" to timestamp
            )

            // ফায়ারবেস রিয়েলটাইম ডাটাবেসে নোটিফিকেশন ডাটা পুশ করা
            databaseRef.push().setValue(notificationData)
                .addOnFailureListener { e ->
                    Log.e("NotificationService", "Failed to upload notification: ${e.message}")
                }

        } catch (e: Exception) {
            Log.e("NotificationService", "Error reading notification: ${e.message}")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        // নোটিফিকেশন রিমুভ হলে যদি ড্যাশবোর্ডে আপডেট করতে চাও, এখানে লজিক লেখা যাবে
    }
}
