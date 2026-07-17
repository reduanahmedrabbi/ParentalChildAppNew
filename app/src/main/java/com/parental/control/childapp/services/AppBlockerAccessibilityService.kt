package com.parental.control.childapp.services

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class AppBlockerAccessibilityService : AccessibilityService() {

    private val blockedApps = HashSet<String>()
    private val databaseRef = FirebaseDatabase.getInstance().getReference("child_device/blocked_apps")

    override fun onCreate() {
        super.onCreate()
        listenForBlockedApps()
    }

    // ফায়ারবেস থেকে ব্লক করা অ্যাপের লিস্ট রিয়েল-টাইমে আপডেট রাখা
    private fun listenForBlockedApps() {
        databaseRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                blockedApps.clear()
                for (childSnapshot in snapshot.children) {
                    val packageName = childSnapshot.getValue(String::class.java)
                    if (packageName != null) {
                        blockedApps.add(packageName)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("AccessibilityService", "Database error: ${error.message}")
            }
        })
    }

    // চাইল্ড যখনই কোনো অ্যাপ বা উইন্ডো পরিবর্তন করবে, এই ফাংশনটি রান হবে
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val currentPackageName = event.packageName?.toString() ?: return

            // যদি ওপেন হওয়া অ্যাপটি ব্লকড লিস্টে থাকে
            if (blockedApps.contains(currentPackageName)) {
                // চাইল্ডকে মূল স্ক্রিনে (Home Screen) ফেরত পাঠিয়ে দেওয়া
                val startMain = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(startMain)
                
                Log.d("AccessibilityService", "Blocked application attempt: $currentPackageName")
            }
        }
    }

    override fun onInterrupt() {
        // সার্ভিসটি কোনো কারণে ইন্টারাপ্ট হলে
    }
}
