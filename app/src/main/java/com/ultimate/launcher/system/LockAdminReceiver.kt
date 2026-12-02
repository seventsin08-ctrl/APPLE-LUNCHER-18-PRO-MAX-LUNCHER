package com.ultimate.launcher.system

import android.app.admin.DeviceAdminReceiver

/** Device admin with only the force-lock policy, used solely for the optional lock gesture. */
class LockAdminReceiver : DeviceAdminReceiver()
