package com.parental.control.childapp

import android.Manifest
importimport android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.parental.control.childapp.receivers.CustomDeviceAdminReceiver
import com.parental.control.childapp.services.ChildMonitoringService

class MainActivity : AppCompatActivity() {

    private val PERMISSION_REQUEST_CODE = 200

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // ফোনে কোনো লেআউট XML ফাইলের ওপর নির্ভর না করে ডাইনামিক ইন্টারফেস তৈরি
        val rootLayout = androidx.constraintlayout.widget.ConstraintLayout(this).apply {
            id = android.view.View.generateViewId()
            setBackgroundColor(android.graphics.Color.parseColor("#F4F6F9"))
        }

        val setupButton = Button(this).apply {
            text = "Activate Protection Services"
            textSize = 18f
            setTextColor(android.graphics.Color.WHITE)
            setBackgroundColor(android.graphics.Color.parseColor("#1A73E8"))
            setPadding(40, 20, 40, 20)
            id = android.view.View.generateViewId()
        }

        rootLayout.addView(setupButton)
        setContentView(rootLayout)

        // বোতামটি একদম স্ক্রিনের মাঝখানে সেট করার জন্য কন্সট্রেইন্ট
        val set = androidx.constraintlayout.widget.ConstraintSet()
        set.clone(rootLayout)
        set.centerHorizontally(setupButton.id, rootLayout.id)
        set.centerVertically(setupButton.id, rootLayout.id)
        set.applyTo(rootLayout)

        setupButton.setOnClickListener {
            checkAndRequestRuntimePermissions()
        }
    }

    // রানটাইম পারমিশন (ক্যামেরা, লোকেশন, স্টোরেজ, অডিও) চেক ও রিকোয়েস্ট করা
    private fun checkAndRequestRuntimePermissions() {
        val permissionsNeeded = mutableListOf<String>()

        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        )

        // অ্যান্ড্রয়েড ১৩+ এর জন্য মিডিয়া পারমিশন
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsNeeded.add(Manifest.permission.READ_MEDIA_IMAGES)
            permissionsNeeded.add(Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            permissionsNeeded.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        for (permission in permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                permissionsNeeded.add(permission)
            }
        }

        if (permissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissionsNeeded.toTypedArray(), PERMISSION_REQUEST_CODE)
        } else {
            proceedToSystemPermissions()
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST_CODE) {
            proceedToSystemPermissions()
        }
    }

    // ডিপ সিস্টেম পারমিশনগুলো (Admin, Accessibility, Notification) একটার পর একটা ওপেন করা
    private fun proceedToSystemPermissions() {
        val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(this, CustomDeviceAdminReceiver::class.java)

        // ১. ডিভাইস অ্যাডমিন পারমিশন চেক
        if (!devicePolicyManager.isAdminActive(adminComponent)) {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Required for remote locking protection.")
            }
            startActivity(intent)
            Toast.makeText(this, "Please enable Device Administrator", Toast.LENGTH_LONG).show()
            return
        }

        // ২. নোটিফিケーション লিসেনার পারমিশন চেক
        if (!isNotificationServiceEnabled()) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            Toast.makeText(this, "Please enable Notification Access", Toast.LENGTH_LONG).show()
            return
        }

        // ৩. অ্যাক্সেসিবিলিটি সার্ভিস (অ্যাপ ব্লকার) পারমিশন চেক
        if (!isAccessibilityServiceEnabled()) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            Toast.makeText(this, "Please enable Secure Child Link in Accessibility Services", Toast.LENGTH_LONG).show()
            return
        }

        // সব পারমিশন ওকে থাকলে মূল মনিটরিং ব্যাকগ্রাউন্ড সার্ভিস চালু করা
        startMonitoringService()
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(packageName)
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponentName = ComponentName(this, com.parental.control.childapp.services.AppBlockerAccessibilityService::class.java).flattenToString()
        val settingValue = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        return settingValue != null && settingValue.contains(expectedComponentName)
    }

    private fun startMonitoringService() {
        val serviceIntent = Intent(this, ChildMonitoringService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        Toast.makeText(this, "All Security Engines Activated. System Secure.", Toast.LENGTH_LONG).show()
        finish() // পারমিশন শেষ হলে অ্যাপের মেইন উইন্ডো বন্ধ হয়ে ব্যাকগ্রাউন্ডে চলে যাবে
    }
}
