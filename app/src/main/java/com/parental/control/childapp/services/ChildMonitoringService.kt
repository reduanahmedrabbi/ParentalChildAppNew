package com.parental.control.childapp.services

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.android.gms.location.*
import com.google.firebase.database.*
import com.parental.control.childapp.receivers.CustomDeviceAdminReceiver

class ChildMonitoringService : Service() {

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    private val databaseRef = FirebaseDatabase.getInstance().getReference("child_device")
    
    override fun onCreate() {
        super.onCreate()
        startForegroundServiceChannel()
        initLocationTracker()
        listenForRemoteCommands()
    }

    // ব্যাকগ্রাউন্ডে অ্যাপটি সচল রাখার জন্য একটি সাইলেন্ট নোটিফিকেশন চ্যানেল তৈরি
    private fun startForegroundServiceChannel() {
        val channelId = "child_monitor_service"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId, "System Protection Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }

        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Child Environment Guard Active")
            .setContentText("Protecting device analytics in background...")
            .setSmallIcon(android.R.drawable.ic_secure)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        startForeground(101, notification)
    }

    // রিয়েল-টাইম লোকেশন ট্র্যাকিং সেটআপ
    @SuppressLint("MissingPermission")
    private fun initLocationTracker() {
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 30000) // প্রতি ৩০ সেকেন্ড পর পর
            .setMinUpdateIntervalMillis(15000)
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                for (location in locationResult.locations) {
                    uploadLocationToFirebase(location)
                }
            }
        }

        fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, mainLooper)
    }

    private fun uploadLocationToFirebase(location: Location) {
        val locationData = hashMapOf(
            "latitude" to location.latitude,
            "longitude" to location.longitude,
            "timestamp" to System.currentTimeMillis()
        )
        databaseRef.child("live_location").setValue(locationData)
    }

    // অ্যাডমিন প্যানেল (Firebase) থেকে রিমোট কমান্ড লিসেন করা
    private fun listenForRemoteCommands() {
        databaseRef.child("commands").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val command = snapshot.child("action").getValue(String::class.java) ?: return
                
                when (command) {
                    "LOCK_DEVICE" -> executeRemoteLock()
                    "CAPTURE_FRONT_CAMERA" -> Log.d("ChildService", "Front Camera trigger queued")
                    "CAPTURE_BACK_CAMERA" -> Log.d("ChildService", "Back Camera trigger queued")
                    "START_MIC_RECORD" -> Log.d("ChildService", "Microphone audio engine queued")
                }
                
                // কমান্ড এক্সিকিউট হওয়ার পর কমান্ড পাথটি ক্লিয়ার করে দেওয়া যাতে লুপ না হয়
                databaseRef.child("commands").setValue(null)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.e("ChildService", "Command listener failed: ${error.message}")
            }
        })
    }

    // দূর থেকে চাইল্ডের ফোন ইনস্ট্যান্ট লক করার লজিক
    private fun executeRemoteLock() {
        val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(this, CustomDeviceAdminReceiver::class.java)
        
        if (devicePolicyManager.isAdminActive(adminComponent)) {
            devicePolicyManager.lockNow()
            Log.d("ChildService", "Device locked via admin command successfully")
        } else {
            Log.e("ChildService", "Cannot lock device: Admin permissions missing")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY // কোনো কারণে সিস্টেম কিল করলে অ্যাপ নিজে নিজেই রিস্টার্ট হবে
    }

    override fun onDestroy() {
        super.onDestroy()
        fusedLocationClient.removeLocationUpdates(locationCallback)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
