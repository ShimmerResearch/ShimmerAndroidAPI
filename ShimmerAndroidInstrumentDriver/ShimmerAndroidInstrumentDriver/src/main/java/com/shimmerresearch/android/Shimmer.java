//Rev_1.7
/*
 * Copyright (c) 2010 - 2014, Shimmer Research, Ltd.
 * All rights reserved

 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:

 *     * Redistributions of source code must retain the above copyright
 *       notice, this list of conditions and the following disclaimer.
 *     * Redistributions in binary form must reproduce the above
 *       copyright notice, this list of conditions and the following
 *       disclaimer in the documentation and/or other materials provided
 *       with the distribution.
 *     * Neither the name of Shimmer Research, Ltd. nor the names of its
 *       contributors may be used to endorse or promote products derived
 *       from this software without specific prior written permission.

 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT
 * LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR
 * A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT
 * OWNER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL,
 * SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT
 * LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE,
 * DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY
 * THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE
 * OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 *
 * @author Jong Chern Lim, Ruaidhri Molloy
 * @date   October, 2013
 *
 * Changes since 1.6
 * - cancel timers for log and stream upon disconnect
 *
 * Changes since 1.5.1
 * - move response time out to ShimmerBluetooth
 *
 * Changes since 1.5 (12 May 2014, RM first revision)
 * - Addition of Strain Gauge for Shimmer3
 *
 *  Changes since beta 1.4
 *  - updated lowbattindicator for Shimmer2r
 *
 *  Changes since beta 1.3.1 (17 Oct 2013)
 *  - added get method for mPressureResolution 
 *  - updated the smart accel mode, which was over complicating things, right now there are two modes, smart accel mode will include 'Accelerometer X'. 'Accelerometer X' is picked based on which accelerometer meets the defined range and has the lowest noise. For backward compatibility users are advised to use Smart Mode. Normal_Mode will not add 'Accelerometer X'.
 *  - fixed boolean indicator for gyro on the fly method  
 *  - fixed getListofEnabledSensors method
 *  - fixed decimalformat which was returning commas for decimal points for certain regions/locale
 *  - fixed a bug when using max number of sensors on Shimmer3
 *  - updated initialize2r method which was not reading the magrange
 *  - fixed a bug with the pressure sensor calibration parameters
 *  - rename NORMAL_MODE to ACCEL_NORMAL_MODE
 *  - added support for Shimmer3 GSR
 *  - minor fix to ACCEL_NORMAL_MODE
 *  - added rawdata and systemtimestamp to objectcluster
 *  - add option to disable the calibration of data, see function enableCalibration()
 *  - removed mgetdatainstructions, not used for anything
 *  - added support for saving and retrieving rawcalibrationparams, should only be used after connected to a device
 *  - updated various variables to protected so it can be inherited
 *  - switch logfile id to mClassName from "Shimmer"
 *  - fixed initialize Shimmer3, maggain and gyrorange being set wrongly
 *  - Shimmer3 GSR support
 *  - Updated the structure to allow future addons (.eg. ShimmerFile , ShimmerBTLE, Shimmer802_15_4) which will all inherit ShimmerObject, also will allow exporting the code to non andoid use, users will just have to remove Shimmer.java which has the Android related code
 *  - Support for internal exp power (Shimmer3) added
 *  
 *  Changes since beta 1.2 (14 Oct 2013)
 *  - added support read data for Shimmer3 pressure sensor
 *  - added support to set pressure resolution
 * 
 *  Changes since beta 1.1.3 (10 Oct 2013)
 *  - updated to work with Boilerplate and to fix a bug with version control as there is BTStream 0.1.0 and Boilerplate 0.1.0 
 *  - minor change to comments
 *  - fixed twos complement function
 *   
 *  Changes since beta 1.1.2 (1 Oct 2013)
 *  - mag gain command implemented for Shimmer2
 *  
 *  Changes since beta 1.1.1 (17 July 2013)
 *  - 
 *  - added support for dual accelerometer mode for Shimmer 3
 *  - updated wide range accel from i12> to i16 and updated default calibration values
 *  
 *  Changes since beta 1.0.2 (17 July 2013)
 *  - started integration with Shimmer 3, major changes include the use of i16* now. This indicates array of bytes where MSB is on the far left/smallest index number of the array.
 *  - minor fix to the stop streaming command, causing it to block the inputstream, and not being able to clear the bytes from minstream
 *  - added default calibration parameters for Shimmer 3
 *  - added functionality for internal and external adc
 *  - added new constructor to support setup device on connect (Shimmer 3)
 *  
 * Changes since beta 1.0.1 (20 June 2013)
 * - Fix the no response bug, through the use of the function dummyreadSamplingRate()
 * - Updates to allow operation with Boilerplate
 * - add get functions for lower power mag and gyro cal on the fly
 * 
 * Changes since beta 1.0 (21 May 2013)
 * - Added support for on the fly gyro offset calibration
 * - Added quartenions
 * - Convert to an instruction stack format, no longer supports Boilerplate
 * 
 * Changes since beta 0.9 (1 January 2013)
 * 
 * - Packet Reception Rate is now provided, whenever a packet loss detected a message is sent via handler, see MESSAGE_PACKET_LOSS_DETECTED
 * - Changed Accel cal parameters
 * - Added default cal parameters for the other accel ranges, if default accel range is being used, changing the accel range will change the defaults automatically as well
 * - Revised the GSR calibration method, now uses a linear fit
 * - Batt Voltage Monitoring
 * - Sensor Conflict checks, have to wire the handler in order to see the msgs
 * - Bug fix, timer wasnt triggering when waiting for response which was not received, causing the driver to get stuck in a loop
 * - Added retrieve all,ecg & emg calibration parameters, only works with Boilerplate >= 1.0
 * - Rearranged the data reception section, to accommodate for in streaming ack detection
 * - Added uncalibrated heart rate, which is a pulse now, with the value being the time difference between the last pulse and the current one
 * - Updated the name of the formats, units and property names, so as to stay consistent with the rest of the instrument drivers
 * - Low Battery Voltage warning at 3.4V where LED turns yellow
 * - Added Packet Reception Rate monitoring
 * - Added MESSAGE_NOT_SYNC for MSS support
 * - Updated the initialization process, if a connection fails during the initialization process, disconnect is done immediately
 * - Update Toggle LED
 * - Switched to the use of createInsecureRfcommSocketToServiceRecord 
 * - ECG and EMG units have a * (mVolts*) as an indicator when default parameters are used
 * - SR 30 support
 * - Orientation 
 * - Support for low and high power Mag (high power == high sampling rate Mag)
 * - Support for different mag range
 * - Updated the execution model when transmitting commands, now uses a thread, and will improve Main UI thread latency 
 
 * */

package com.shimmerresearch.android;

import static android.content.Context.BLUETOOTH_SERVICE;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Message;
import android.util.Log;

import com.shimmerresearch.bluetooth.BluetoothProgressReportPerCmd;
import com.shimmerresearch.bluetooth.BtCommandDetails;
import com.shimmerresearch.bluetooth.ShimmerBluetooth;
import com.shimmerresearch.comms.wiredProtocol.ShimmerCrc;
import com.shimmerresearch.driver.CallbackObject;
import com.shimmerresearch.driver.Configuration.COMMUNICATION_TYPE;

import com.shimmerresearch.driver.ObjectCluster;
import com.shimmerresearch.driver.ShimmerDevice;
import com.shimmerresearch.driver.ShimmerMsg;
import com.shimmerresearch.driver.shimmer2r3.ConfigByteLayoutShimmer3;
import com.shimmerresearch.driver.shimmer4sdk.Shimmer4sdk;
import com.shimmerresearch.driverUtilities.ShimmerBattStatusDetails;
import com.shimmerresearch.driverUtilities.ShimmerVerDetails;
import com.shimmerresearch.driverUtilities.UtilShimmer;
import com.shimmerresearch.exceptions.ShimmerException;
import com.shimmerresearch.exgConfig.ExGConfigOptionDetails;

import org.apache.commons.lang3.ArrayUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import it.gerdavax.easybluetooth.BtSocket;
import it.gerdavax.easybluetooth.LocalDevice;
import it.gerdavax.easybluetooth.RemoteDevice;
//import java.io.FileOutputStream;

public class Shimmer extends ShimmerBluetooth{
	//generic UUID for serial port protocol
	private UUID mSPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
	// Message types sent from the Shimmer Handler

	/**
	 *
	 * @deprecated This MSG are now in ShimmerBluetooth, the values have been changed to match those in ShimmerBluetooth
	 */
	@Deprecated
	public static final int MESSAGE_STATE_CHANGE = 0; //changed to 0 to match Shimmer Bluetooth, this messages should no longer be used but kept for backward compatibility
	@Deprecated
	public static final int MESSAGE_READ = 2;
	@Deprecated
	public static final int MESSAGE_ACK_RECEIVED = 4;
	@Deprecated
	public static final int MESSAGE_DEVICE_NAME = 5;

	public static final int MESSAGE_TOAST = 999;

	@Deprecated
	public static final int MESSAGE_STOP_STREAMING_COMPLETE = 9;
	@Deprecated
	public static final int MESSAGE_PACKET_LOSS_DETECTED = 11;
	@Deprecated
	public static final int MESSAGE_LOG_AND_STREAM_STATUS_CHANGED = 13;
	@Deprecated
	public static final int MESSAGE_PROGRESS_REPORT = 14;
	
	// Key names received from the Shimmer Handler 
	public static final String TOAST = "toast";
	transient private final BluetoothAdapter mAdapter;
	//transient public final Handler mHandler;

	transient private ConnectThread mConnectThread;
	// volatile: stop() nulls it on the caller's thread while the IO thread writes through it
	transient private volatile ConnectedThread mConnectedThread;
	private boolean mDummy=false;
	transient private LocalDevice localDevice;
	//private InputStream mInputStream=null;
	//private DataInputStream mInStream=null;
	transient private DataInputStream mInStream;
	//private BufferedInputStream mInStream=null;
	transient private OutputStream mmOutStream=null;

	@Deprecated
	public static final int MSG_STATE_FULLY_INITIALIZED = 3;  // This is the connected state, indicating the device has establish a connection + tx/rx commands and reponses (Initialized)
	public static final int MSG_STATE_STREAMING = 4;
	public static final int MSG_STATE_STOP_STREAMING = 5;

	transient private Context mContext;
	protected String mClassName="Shimmer";

	private int mBluetoothLib=0;												// 0 = default lib, 1 = arduino lib
	transient private BluetoothAdapter mBluetoothAdapter = null;
	transient List<Handler> mHandlerList = new ArrayList<Handler>();
	{
		setEnableProcessMarker(false);
	}
	private boolean mContinuousStateUpdates = true;


	{
		setUseInfoMemConfigMethod(true);
	}

	protected  void unregisterDisconnectListener(){
		if(mContext!=null) {
			try {
				mContext.unregisterReceiver(mReceiver);
			} catch (Exception ex){
				System.out.println(ex);
			}
		}
	}

	protected  void registerDisconnectListener(){
		if(mContext!=null) {
			System.out.println("initialize process 0) register disconnect listener");
			BluetoothAdapter bluetoothAdapter = null;
			if (android.os.Build.VERSION.SDK_INT >= 18) {
				BluetoothManager bluetoothManager = (BluetoothManager) mContext.getSystemService(BLUETOOTH_SERVICE);
				bluetoothAdapter = bluetoothManager.getAdapter();
			} else bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();

			IntentFilter filter = new IntentFilter(bluetoothAdapter.ACTION_STATE_CHANGED);
			filter.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
			filter.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
			mContext.registerReceiver(mReceiver, filter);
		}
	}

	/**
	 * This constructor is for applications that only require one Handler.
	 * @param handler add handler to receive msgs from the shimmer class
	 */
	public Shimmer(Handler handler, Context context) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(0, handler);
//		mContinousSync=continousSync;
		mSetupDeviceWhileConnecting=false;
		mUseProcessingThread = true;
		mContext = context;
	}
	// The BroadcastReceiver that listens for discovered devices and
	// changes the title when discovery is finished
	transient private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
		@Override
		public void onReceive(Context context, Intent intent) {
			String action = intent.getAction();
			// When discovery finds a device
			if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(action)) {
				BluetoothDevice device = intent
						.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);

				String macAdd = device.getAddress();
				if (macAdd.equals(mMyBluetoothAddress)){
					connectionLost();
				}
			}
		}
	};

	/**
	 * This constructor is for applications requiring more than one Handler so as to receive the msg
	 * in multiple threads.
	 * @param handlerList this is an ArrayList containing multiple Handlers
	 */
	public Shimmer(ArrayList<Handler> handlerList, Context context) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList = handlerList;
		mSetupDeviceWhileConnecting = false;
		mUseProcessingThread = true;
		mContext = context;
	}

	/**
	 *
	 * @deprecated Do not use this method!
	 * myName will not be set as the shimmer user assigned name
	 */
	@Deprecated
	public Shimmer(Handler handler, String myName, Boolean continousSync) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		mShimmerUserAssignedName=myName;
//		mContinousSync=continousSync;
		mSetupDeviceWhileConnecting=false;
		mUseProcessingThread = true;
	}
	/**
	 *
	 * @deprecated Do not use this method!
	 * myName will not be set as the shimmer user assigned name
	 */
	@Deprecated
	public Shimmer(Context context, Handler handler, String myName, Boolean continousSync) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		mShimmerUserAssignedName=myName;
//		mContinousSync=continousSync;
		mSetupDeviceWhileConnecting=false;
		mUseProcessingThread = true;
	}
	
	
	/**
	 * Constructor. Prepares a new Bluetooth session. Additional fields allows the device to be set up immediately.
	 * @param context  The UI Activity Context
	 * @param handler  A Handler to send messages back to the UI Activity
	 * @param myName  To allow the user to set a unique identifier for each Shimmer device
	 * @param samplingRate Defines the sampling rate
	 * @param accelRange Defines the Acceleration range. Valid range setting values for the Shimmer 2 are 0 (+/- 1.5g), 1 (+/- 2g), 2 (+/- 4g) and 3 (+/- 6g). Valid range setting values for the Shimmer 2r are 0 (+/- 1.5g) and 3 (+/- 6g).
	 * @param gsrRange Numeric value defining the desired gsr range. Valid range settings are 0 (10kOhm to 56kOhm),  1 (56kOhm to 220kOhm), 2 (220kOhm to 680kOhm), 3 (680kOhm to 4.7MOhm) and 4 (Auto Range).
	 * @param setEnabledSensors Defines the sensors to be enabled (e.g. 'Shimmer.SENSOR_ACCEL|Shimmer.SENSOR_GYRO' enables the Accelerometer and Gyroscope)
	 * @param continousSync A boolean value defining whether received packets should be checked continuously for the correct start and end of packet.
	 */
	@Deprecated
	public Shimmer(Context context, Handler handler, String myName, double samplingRate, int accelRange, int gsrRange, long setEnabledSensors, boolean continousSync) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setSamplingRateShimmer(samplingRate);
		setDigitalAccelRange(accelRange); //		mAccelRange = accelRange;
		mGSRRange = gsrRange;
		mSetEnabledSensors=setEnabledSensors;
		mShimmerUserAssignedName = myName;
		mSetupDeviceWhileConnecting = true;
//		mContinousSync = continousSync;
		mUseProcessingThread = true;
	}

	/**
	 * Constructor. Prepares a new Bluetooth session. Additional fields allows the device to be set up immediately.
	 * @param context  The UI Activity Context
	 * @param handler  A Handler to send messages back to the UI Activity
	 * @param myName  To allow the user to set a unique identifier for each Shimmer device
	 * @param samplingRate Defines the sampling rate
	 * @param accelRange Defines the Acceleration range. Valid range setting values for the Shimmer 2 are 0 (+/- 1.5g), 1 (+/- 2g), 2 (+/- 4g) and 3 (+/- 6g). Valid range setting values for the Shimmer 2r are 0 (+/- 1.5g) and 3 (+/- 6g).
	 * @param gsrRange Numeric value defining the desired gsr range. Valid range settings are 0 (10kOhm to 56kOhm),  1 (56kOhm to 220kOhm), 2 (220kOhm to 680kOhm), 3 (680kOhm to 4.7MOhm) and 4 (Auto Range).
	 * @param setEnabledSensors Defines the sensors to be enabled (e.g. 'Shimmer.SENSOR_ACCEL|Shimmer.SENSOR_GYRO' enables the Accelerometer and Gyroscope)
	 * @param continousSync A boolean value defining whether received packets should be checked continuously for the correct start and end of packet.
	 */
	@Deprecated
	public Shimmer(Context context, Handler handler, String myName, double samplingRate, int accelRange, int gsrRange, long setEnabledSensors, boolean continousSync, int magRange) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setSamplingRateShimmer(samplingRate);
		setDigitalAccelRange(accelRange); //		mAccelRange = accelRange;
		setMagRange(magRange); // mMagRange = magRange;
		mGSRRange = gsrRange;
		mSetEnabledSensors=setEnabledSensors;
		mShimmerUserAssignedName = myName;
		mSetupDeviceWhileConnecting = true;
//		mContinousSync = continousSync;
		mUseProcessingThread = true;
	}

	
	/**
	 * Constructor. Prepares a new Bluetooth session. Additional fields allows the device to be set up immediately.
	 * @param context  The UI Activity Context
	 * @param handler  A Handler to send messages back to the UI Activity
	 * @param myName  To allow the user to set a unique identifier for each Shimmer device
	 * @param samplingRate Defines the sampling rate
	 * @param accelRange Defines the Acceleration range. Valid range setting values for the Shimmer 2 are 0 (+/- 1.5g), 1 (+/- 2g), 2 (+/- 4g) and 3 (+/- 6g). Valid range setting values for the Shimmer 2r are 0 (+/- 1.5g) and 3 (+/- 6g).
	 * @param gsrRange Numeric value defining the desired gsr range. Valid range settings are 0 (10kOhm to 56kOhm),  1 (56kOhm to 220kOhm), 2 (220kOhm to 680kOhm), 3 (680kOhm to 4.7MOhm) and 4 (Auto Range).
	 * @param setEnabledSensors Defines the sensors to be enabled (e.g. 'Shimmer.SENSOR_ACCEL|Shimmer.SENSOR_GYRO' enables the Accelerometer and Gyroscope)
	 * @param continousSync A boolean value defining whether received packets should be checked continuously for the correct start and end of packet.
	 */
	@Deprecated
	public Shimmer(Context context, Handler handler, String myName, double samplingRate, int accelRange, int gsrRange, long setEnabledSensors, boolean continousSync, boolean enableLowPowerAccel, boolean enableLowPowerGyro, boolean enableLowPowerMag, int gyroRange, int magRange) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setSamplingRateShimmer(samplingRate);
		setDigitalAccelRange(accelRange); // mAccelRange = accelRange;
		mGSRRange = gsrRange;
		mSetEnabledSensors=setEnabledSensors;
		mShimmerUserAssignedName = myName;
		mSetupDeviceWhileConnecting = true;
//		mContinousSync = continousSync;

		setLowPowerMag(enableLowPowerMag);
		setLowPowerAccelWR(enableLowPowerAccel);
		setLowPowerGyro(enableLowPowerGyro);

		setGyroRange(gyroRange); //	mGyroRange = gyroRange;
		setMagRange(magRange); // mMagRange = magRange;
		mUseProcessingThread = true;
	}


	/**
	 * Constructor. Prepares a new Bluetooth session. Additional fields allows the device to be set up immediately.
	 * @param context  The UI Activity Context
	 * @param handler  A Handler to send messages back to the UI Activity
	 * @param myName  To allow the user to set a unique identifier for each Shimmer device
	 * @param samplingRate Defines the sampling rate
	 * @param accelRange Defines the Acceleration range. Valid range setting values for the Shimmer 2 are 0 (+/- 1.5g), 1 (+/- 2g), 2 (+/- 4g) and 3 (+/- 6g). Valid range setting values for the Shimmer 2r are 0 (+/- 1.5g) and 3 (+/- 6g).
	 * @param gsrRange Numeric value defining the desired gsr range. Valid range settings are 0 (10kOhm to 56kOhm),  1 (56kOhm to 220kOhm), 2 (220kOhm to 680kOhm), 3 (680kOhm to 4.7MOhm) and 4 (Auto Range).
	 * @param setEnabledSensors Defines the sensors to be enabled (e.g. 'Shimmer.SENSOR_ACCEL|Shimmer.SENSOR_GYRO' enables the Accelerometer and Gyroscope)
	 * @param continousSync A boolean value defining whether received packets should be checked continuously for the correct start and end of packet.
	 */
	@Deprecated
	public Shimmer(Context context, Handler handler, String myName, double samplingRate, int accelRange, int gsrRange, long setEnabledSensors, boolean continousSync, boolean enableLowPowerAccel, boolean enableLowPowerGyro, boolean enableLowPowerMag, int gyroRange, int magRange,byte[] exg1,byte[] exg2) {
		super();
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setSamplingRateShimmer(samplingRate);
		setDigitalAccelRange(accelRange); //		mAccelRange = accelRange;
		mGSRRange = gsrRange;
		mSetEnabledSensors=setEnabledSensors;
		mShimmerUserAssignedName = myName;
		mSetupDeviceWhileConnecting = true;
//		mContinousSync = continousSync;

		setLowPowerMag(enableLowPowerMag);
		setLowPowerAccelWR(enableLowPowerAccel);
		setLowPowerGyro(enableLowPowerGyro);

		setGyroRange(gyroRange); //	mGyroRange = gyroRange;
		setMagRange(magRange); // mMagRange = magRange;
		mSetupEXG = true;
		mEXG1RegisterArray = exg1;
		mEXG2RegisterArray = exg2;
		mUseProcessingThread = true;
	}

	/** Shimmer 3 Constructor
	 * @param userAssignedName
	 * @param samplingRate
	 * @param accelRange
	 * @param gsrRange
	 * @param sensorIdsToEnable
	 * @param gyroRange
	 * @param magRange
	 * @param orientation
	 * @param pressureResolution
	 * @param context
	 */
	public Shimmer(Handler handler, String userAssignedName, double samplingRate, int accelRange, int gsrRange, Integer[] sensorIdsToEnable, int gyroRange, int magRange, int orientation, int pressureResolution, Context context){
		super(userAssignedName, samplingRate, sensorIdsToEnable, accelRange, gsrRange, gyroRange, magRange, pressureResolution);
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setupOrientation(orientation, samplingRate);
		mUseProcessingThread = true;
		mContext = context;
	}

	/** Shimmer2R Constructor
	 * @param myName
	 * @param samplingRate
	 * @param accelRange
	 * @param gsrRange
	 * @param setEnabledSensors
	 * @param magGain
	 * @param orientation
	 */
	public Shimmer(Handler handler, String myName, double samplingRate, int accelRange, int gsrRange, int setEnabledSensors, int magGain, int orientation, Context context) {
		super(myName,samplingRate, setEnabledSensors, accelRange, gsrRange, magGain);
		setupOrientation(orientation, samplingRate);
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setupOrientation(orientation, samplingRate);
		mUseProcessingThread = true;
		mContext = context;
	}

	/**
	 * Shimmer 3 Constructor with option to enable/disable calibration
	 * @param handler
	 * @param userAssignedName
	 * @param samplingRate
	 * @param accelRange
	 * @param gsrRange
	 * @param sensorIdsToEnable
	 * @param gyroRange
	 * @param magRange
	 * @param orientation
	 * @param pressureResolution
	 * @param enableCalibration
	 */
	public Shimmer(Handler handler, String userAssignedName, double samplingRate, int accelRange, int gsrRange, Integer[] sensorIdsToEnable, int gyroRange, int magRange, int orientation, int pressureResolution, boolean enableCalibration, Context context){
		super(userAssignedName, samplingRate, sensorIdsToEnable, accelRange, gsrRange, gyroRange, magRange, pressureResolution);
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setupOrientation(orientation, samplingRate);
		setEnableCalibration(enableCalibration);
		mUseProcessingThread = true;
		mContext = context;
	}

	/**
	 * Shimmer 2R Constructor with option to enable/disable calibration
	 * @param handler
	 * @param myName
	 * @param samplingRate
	 * @param accelRange
	 * @param gsrRange
	 * @param setEnabledSensors
	 * @param magGain
	 * @param orientation
	 * @param enableCalibration
	 */
	public Shimmer(Handler handler, String myName, double samplingRate, int accelRange, int gsrRange, int setEnabledSensors, int magGain, int orientation, boolean enableCalibration, Context context) {
		super(myName,samplingRate, setEnabledSensors, accelRange, gsrRange, magGain);
		setupOrientation(orientation, samplingRate);
		mAdapter = BluetoothAdapter.getDefaultAdapter();
		mBluetoothRadioState = BT_STATE.DISCONNECTED;
		mHandlerList.add(handler);
		setupOrientation(orientation, samplingRate);
		setEnableCalibration(enableCalibration);
		mUseProcessingThread = true;
		mContext = context;
	}

	/**
	 * Set the current state of the chat connection
	 * @param state  An integer defining the current connection state
	 */
	/*protected synchronized void setState(int state) {
		mState = state;
		// Give the new state to the Handler so the UI Activity can update
		mHandler.obtainMessage(Shimmer.MESSAGE_STATE_CHANGE, state, -1, new ObjectCluster(mShimmerUserAssignedName,getBluetoothAddress())).sendToTarget();
	}*/

	/**
	 * Return the current connection state. */
	/*public synchronized int getShimmerState() {
		return mState;
	}
*/
	/**
	 * Start the ConnectThread to initiate a connection to a remote device. The purpose of having two libraries is because some Stock firmware do not implement the full Bluetooth Stack. In such cases use 'gerdavax'. If problems persist consider installing an aftermarket firmware, with a mature Bluetooth stack.
	 * @param address Bluetooth Address of Device to connect too
	 * @param bluetoothLibrary Supported libraries are 'default' and 'gerdavax'  
	 */
	public synchronized void connect(final String address, String bluetoothLibrary) {
		registerDisconnectListener();
		mIamAlive = false;
		getListofInstructions().clear();
		mFirstTime=true;

		if (bluetoothLibrary=="default"){
			mMyBluetoothAddress=address;
			mBluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
			BluetoothDevice device = mBluetoothAdapter.getRemoteDevice(address);

			// Cancel any thread attempting to make a connection
			if (mBluetoothRadioState == BT_STATE.CONNECTING) {
				if (mConnectThread != null) {mConnectThread.cancel(); mConnectThread = null;}
			}
			// Cancel any thread currently running a connection
			if (mConnectedThread != null) {mConnectedThread.cancel(); mConnectedThread = null;}

			// Start the thread to connect with the given device
			mConnectThread = new ConnectThread(device);
			mConnectThread.start();
			setBluetoothRadioState(BT_STATE.CONNECTING);
		} else if (bluetoothLibrary=="gerdavax"){
			mMyBluetoothAddress=address;
			// Cancel any thread attempting to make a connection
			if (mBluetoothRadioState == BT_STATE.CONNECTING) {
				if (mConnectThread != null) {mConnectThread.cancel(); mConnectThread = null;}
			}
			// Cancel any thread currently running a connection
			if (mConnectedThread != null) {mConnectedThread.cancel(); mConnectedThread = null;}

			if (address == null) return;
			Log.d("ConnectionStatus","Get Local Device  " + address);

			localDevice = LocalDevice.getInstance();
			RemoteDevice device = localDevice.getRemoteForAddr(address);
			new ConnectThreadArduino(device, this).start();
			setBluetoothRadioState(BT_STATE.CONNECTING);
			/*localDevice.init(this, new ReadyListener() {
   			@Override
   			public synchronized void ready() {


   				//localDevice.destroy();


   			}
   		});*/


		}
	}

	/**
	 * Start the ConnectedThread to begin managing a Bluetooth connection
	 * @param socket  The BluetoothSocket on which the connection was made
	 */
	public synchronized void connected(BluetoothSocket socket) {
		System.out.println("initialize process 2) connected and start initialize");
		// Cancel the thread that completed the connection
		if (mConnectThread != null) {mConnectThread.cancel(); mConnectThread = null;}
		// Cancel any thread currently running a connection
		if (mConnectedThread != null) {mConnectedThread.cancel(); mConnectedThread = null;}
		// Start the thread to manage the connection and perform transmissions
		mConnectedThread = new ConnectedThread(socket);
		mIOThread = new IOThread();
		mIOThread.setName("IO Thread " + socket.getRemoteDevice().getAddress());
		mIOThread.start();
		if (mUseProcessingThread){
			mPThread = new ProcessingThread();
			mPThread.setName("P Thread " + socket.getRemoteDevice().getAddress());
			mPThread.start();
		}

		// Send the name of the connected device back to the UI Activity
		//TODO: Delete this...
//		Message msg = mHandler.obtainMessage(Shimmer.MESSAGE_DEVICE_NAME);
//		mHandler.sendMessage(msg);
		sendMsgToHandlerList(Shimmer.MESSAGE_DEVICE_NAME);

		//setState(BT_STATE.CONNECTED);
		initialize();
	}

	/**
	 * Stop all threads
	 */
	public void stop() {
		stopPingTask();
		if (mTimerReadStatus!=null) {
			mTimerReadStatus.cancel();
			mTimerReadStatus.purge();
		}
		
		if (mTimerCheckAlive!=null){
			mTimerCheckAlive.cancel();
			mTimerCheckAlive.purge();
			mTimerCheckAlive = null;
		}
		
		if (mTimerCheckForAckOrResp!=null){
			mTimerCheckForAckOrResp.cancel();
			mTimerCheckForAckOrResp.purge();
		}
		setBluetoothRadioState(BT_STATE.DISCONNECTED);
		mIsStreaming = false;
		mIsInitialised = false;
		if (mIOThread != null) {
			mIOThread.stop = true;
			mIOThread = null;
			if(mUseProcessingThread){ 
				mPThread.stop =true;
				mPThread = null;
			}
			
		}
		if (mConnectThread != null) {
			mConnectThread.cancel(); 
			mConnectThread = null;
		}
		if (mConnectedThread != null) {
			mConnectedThread.cancel();
			mConnectedThread = null;
		}

	}

	@Override
	protected void clearSingleDataPacketFromBuffers(byte[] bufferTemp, int packetSize) {
		byte[] fullBuffer = mByteArrayOutputStream.toByteArray();
		if ((fullBuffer.length-packetSize)<0){
			return;
		}
		byte[] keepBuffer = new byte[fullBuffer.length-packetSize];
		System.arraycopy(fullBuffer,packetSize,keepBuffer,0,keepBuffer.length);
		this.mByteArrayOutputStream.reset();
		try {
			this.mByteArrayOutputStream.write(keepBuffer);
		} catch (IOException e) {
			throw new RuntimeException(e);
		}
		if (this.mEnablePCTimeStamps) {
			for(int i = 0; i < packetSize; ++i) {
				try {
					this.mListofPCTimeStamps.remove(0);
				} catch (Exception var5) {
					this.consolePrintException(var5.getMessage(), var5.getStackTrace());
				}
			}
		}

	}

	/**
	 * With a link CRC on, the firmware sends one after a bare ACK too (the reply
	 * to a SET command). It is the CRC of the single byte 0xFF: F4 65, low byte
	 * first.
	 */
	private static final byte[] BARE_ACK_CRC = ShimmerCrc.shimmerUartCrcCalc(new byte[] {ACK_COMMAND_PROCESSED}, 1);

	/**
	 * The response opcodes of the reads that readBattery() and
	 * readStatusLogAndStream() write straight to the socket while streaming, whose
	 * replies have not arrived yet. They are not queued, so nothing else says that
	 * a reply is due.
	 */
	private final List<Byte> mUnqueuedRepliesAwaited = Collections.synchronizedList(new ArrayList<Byte>());

	@Override
	protected void processPacket() {
		setIamAlive(true);
		byte[] allBytes = mByteArrayOutputStream.toByteArray();
		//consolePrintLn("Byte Array Size: " + allBytes.length);
		if (mByteArrayOutputStream.size()>10000){
			mByteArrayOutputStream.reset();
			mListofPCTimeStamps.clear();
			consolePrintLn("Byte Array Size (reset): " + mByteArrayOutputStream.size());
			return;
		}
		byte[] bufferTemp = new byte[getPacketSizeWithCrc()+2];
		System.arraycopy(allBytes,0,bufferTemp,0,bufferTemp.length);
		//Data packet followed by another data packet
		if(bufferTemp[0]==DATA_PACKET
				&& bufferTemp[getPacketSizeWithCrc()+1]==DATA_PACKET){

			if (mBtCommsCrcModeCurrent != BT_CRC_MODE.OFF && !checkCrc(bufferTemp, getPacketSize() + 1)) {
				discardFirstBufferByte();
				return;
			}

			//Handle the data packet
			processDataPacket(bufferTemp);
			clearSingleDataPacketFromBuffers(bufferTemp, getPacketSizeWithCrc()+1);
		}

		//Data packet followed by an ACK (suggesting an ACK in response to a SET BT command or else a BT response command)
		else if(bufferTemp[0]==DATA_PACKET
				&& bufferTemp[getPacketSizeWithCrc()+1]==ACK_COMMAND_PROCESSED){

			//With a link CRC on, a bare ACK is followed by its own CRC rather than
			//by the next packet
			if(isBareAckCrcSoFar(allBytes)){
				int bareAckEnd = getPacketSizeWithCrc()+2+mBtCommsCrcModeCurrent.getNumCrcBytes();
				if(allBytes.length<bareAckEnd){
					return; //wait for the rest of the ACK's CRC
				}

				//Firstly handle the data packet. If its CRC fails, only the packet is
				//dropped: the ACK's own CRC has already checked out.
				if(checkCrc(bufferTemp, getPacketSize()+1)){
					processDataPacket(bufferTemp);
				}
				else {
					printLogDataForDebugging("CRC error in the data packet before an ACK, packet discarded");
				}
				clearSingleDataPacketFromBuffers(bufferTemp, bareAckEnd); //clear the packet, the ACK and its CRC

				//Then handle the ACK from the last SET command
				processAckWhileStreaming();
				return;
			}

			if(mByteArrayOutputStream.size()>getPacketSizeWithCrc()+2){
				allBytes = mByteArrayOutputStream.toByteArray();
				bufferTemp = new byte[getPacketSizeWithCrc()+3]; //check if the next byte is data packet
				System.arraycopy(allBytes,0,bufferTemp,0,bufferTemp.length);
				//With no link CRC, a bare ACK is followed by the next packet, or by the
				//next ACK when the unit answers while its data packets are paused
				//(DEV-1291). That ACK is left at the start of the buffer.
				if(bufferTemp[getPacketSizeWithCrc()+2]==DATA_PACKET
						|| (bufferTemp[getPacketSizeWithCrc()+2]==ACK_COMMAND_PROCESSED && mBtCommsCrcModeCurrent==BT_CRC_MODE.OFF)){
					//Firstly handle the data packet
					processDataPacket(bufferTemp);
					clearSingleDataPacketFromBuffers(bufferTemp, getPacketSizeWithCrc()+2); //clear an extra byte which is the ack

					//Then handle the ACK from the last SET command
					processAckWhileStreaming();
				}

				//this is for LogAndStream support: an in-stream response, the reply to a
				//GET command or the firmware's unsolicited status push
				else if(isSupportedInStreamCmds() && bufferTemp[getPacketSizeWithCrc()+2]==INSTREAM_CMD_RESPONSE){
					processInstreamResponseWhileStreaming(getPacketSizeWithCrc()+1);
				}
				else {
					printLogDataForDebugging("Unknown parsing error while streaming");
					discardFirstBufferByte(); //throw the first byte away
				}
			}
			/*
			if(mByteArrayOutputStream.size()>getPacketSizeWithCrc()+2){
				printLogDataForDebugging("Unknown packet error (check with JC):\tExpected: " + (getPacketSizeWithCrc()+2) + "bytes but buffer contains " + mByteArrayOutputStream.size() + "bytes");
				discardFirstBufferByte(); //throw the first byte away
			}
			 */

		}
		//Data packet followed by a NACK: a command refused while streaming, e.g. a SET
		//blocked because the device is sensing, or a log start it cannot carry out
		//(DEV-1431). Ported from the driver's processPacket(): this parser had no NACK
		//branch, so the NACK was thrown away with the packet before it, and the ACK
		//timer then took START_LOGGING_ONLY_COMMAND for started.
		else if(bufferTemp[0]==DATA_PACKET
				&& bufferTemp[getPacketSizeWithCrc()+1]==NACK_COMMAND_PROCESSED){

			//With a link CRC on, the NACK is followed by its own CRC, as a bare ACK
			//is, rather than by the next packet
			if(!isBareNackCrcSoFar(allBytes)){
				printLogDataForDebugging("0xFE after a data packet is not a NACK: its CRC does not match");
				discardFirstBufferByte(); //throw the first byte away
				return;
			}
			int bareNackEnd = getPacketSizeWithCrc()+2+mBtCommsCrcModeCurrent.getNumCrcBytes();
			if(allBytes.length<bareNackEnd){
				return; //wait for the rest of the NACK's CRC
			}

			//Firstly handle the data packet. If its CRC fails, only the packet is
			//dropped: the NACK's own CRC has already checked out.
			if(mBtCommsCrcModeCurrent==BT_CRC_MODE.OFF || checkCrc(bufferTemp, getPacketSize()+1)){
				processDataPacket(bufferTemp);
			}
			else {
				printLogDataForDebugging("CRC error in the data packet before a NACK, packet discarded");
			}
			clearSingleDataPacketFromBuffers(bufferTemp, bareNackEnd); //clear the packet, the NACK and its CRC

			//Then fail the command in flight, as the driver does: the refused
			//instruction is retired, and a refused log start leaves the device not
			//logging (eventLogStartRefused). With no command in flight a NACK has
			//nothing to refuse.
			if(mWaitForAck){
				processNackFromCommand();
			}
			else {
				printLogDataForDebugging("NACK received while streaming with no command awaiting a reply - ignored");
			}
		}
		//TODO: ACK in bufferTemp[0] not handled
		//else if
		else {
			printLogDataForDebugging("Packet syncing problem:\tExpected: " + (getPacketSizeWithCrc()+2) + "bytes. Buffer contains " + mByteArrayOutputStream.size() + "bytes"
					+ "\nBuffer = " + UtilShimmer.bytesToHexStringWithSpacesFormatted(mByteArrayOutputStream.toByteArray()));
			discardFirstBufferByte(); //throw the first byte away
		}
	}

	/**
	 * Whether the bytes received so far after the ACK that follows a data packet
	 * are the CRC on a bare ACK. Nothing else can start that way: an in-stream
	 * response starts 0x8A, a data packet 0x00, and no response opcode is 0xF4.
	 *
	 * @param allBytes the contents of mByteArrayOutputStream
	 */
	private boolean isBareAckCrcSoFar(byte[] allBytes) {
		int crcStart = getPacketSizeWithCrc()+2;
		int numCrcBytesReceived = Math.min(allBytes.length-crcStart, mBtCommsCrcModeCurrent.getNumCrcBytes());
		if(numCrcBytesReceived<=0){
			return false;
		}
		for(int i=0;i<numCrcBytesReceived;i++){
			if(allBytes[crcStart+i]!=BARE_ACK_CRC[i]){
				return false;
			}
		}
		return true;
	}

	/** The same for a NACK, the refusal of a command: the CRC of 0xFE is C5 56. */
	private static final byte[] BARE_NACK_CRC = ShimmerCrc.shimmerUartCrcCalc(new byte[] {NACK_COMMAND_PROCESSED}, 1);

	/**
	 * Whether the bytes received so far after the NACK that follows a data packet
	 * agree with the CRC on a bare NACK, none of it having arrived counting as
	 * agreeing. With no link CRC there is nothing to check: a data packet can
	 * only be followed by another packet's 0x00, an ACK or a NACK.
	 *
	 * @param allBytes the contents of mByteArrayOutputStream
	 */
	private boolean isBareNackCrcSoFar(byte[] allBytes) {
		int crcStart = getPacketSizeWithCrc()+2;
		int numCrcBytesReceived = Math.min(allBytes.length-crcStart, mBtCommsCrcModeCurrent.getNumCrcBytes());
		for(int i=0;i<numCrcBytesReceived;i++){
			if(allBytes[crcStart+i]!=BARE_NACK_CRC[i]){
				return false;
			}
		}
		return true;
	}

	/** Handles a bare ACK received while streaming: the reply to the last SET command */
	private void processAckWhileStreaming() {
		if(isKnownSetCommand(mCurrentCommand)){
			stopTimerCheckForAckOrResp(); //cancel the ack timer
			mWaitForAck=false;

			processAckFromSetCommand(mCurrentCommand);

			mTransactionCompleted = true;
			setInstructionStackLock(false);
		}
		printLogDataForDebugging("Ack Received for Command: \t\t\t" + btCommandToString(mCurrentCommand));
	}

	/**
	 * Checks the CRC of the data packet at the start of bufferTemp. It leaves the
	 * buffers alone, so the caller decides what to discard.
	 * <p>
	 * The driver's own checkCrc() (0.11.8_beta and earlier) also skips to the
	 * next frame when a 2-byte CRC fails on its second byte, and processPacket()
	 * then discarded a byte more: the start of the next packet. DEV-1147 takes
	 * the skip out of the driver; once the driver pin includes that, this
	 * override can go.
	 */
	@Override
	public boolean checkCrc(byte[] bufferTemp, int length) {
		byte[] crcCalc = ShimmerCrc.shimmerUartCrcCalc(bufferTemp, length);

		if (mBtCommsCrcModeCurrent == BT_CRC_MODE.ONE_BYTE_CRC || mBtCommsCrcModeCurrent == BT_CRC_MODE.TWO_BYTE_CRC) {
			// + 1 as this is the location of the CRC's LSB
			if (bufferTemp[getPacketSize() + 1] != crcCalc[0]) {
				return false;
			}
		}

		if (mBtCommsCrcModeCurrent == BT_CRC_MODE.TWO_BYTE_CRC) {
			// + 2 as this is the location of the CRC's MSB
			if (bufferTemp[getPacketSize() + 2] != crcCalc[1]) {
				return false;
			}
		}
		return true;
	}

	protected void discardFirstBufferByte(){
		byte[] bTemp = mByteArrayOutputStream.toByteArray();
		mByteArrayOutputStream.reset();
		mByteArrayOutputStream.write(bTemp, 1, bTemp.length-1); //this will throw the first byte away
		if(mEnablePCTimeStamps) {
			mListofPCTimeStamps.remove(0);
		}
		consolePrintLn("Throw Byte" + UtilShimmer.bytesToHexStringWithSpacesFormatted(bTemp));
	}

	/**
	 * Handles an in-stream response while streaming:
	 * [data packet][ACK][INSTREAM_CMD_RESPONSE][response opcode][payload], then
	 * the link CRC if one is on. It is the reply to GET_STATUS_COMMAND,
	 * GET_VBATT_COMMAND or GET_DIR_COMMAND, or the status push the firmware
	 * sends unprompted. While the unit's data packets are paused, a reply comes
	 * with no data packet before it (see processAckAtStartOfBuffer()).
	 * <p>
	 * processWhileStreaming() reads whatever has arrived, so the response can be
	 * split across reads anywhere. Nothing is done until all of it, its CRC
	 * included, is in the buffer. Then it is parsed from the buffer, the data
	 * packet is passed on, and the packet, the response and its CRC are consumed
	 * exactly once. This holds in every streaming state: the driver's
	 * processInstreamResponse() reads the response from the socket, which only
	 * suits its own byte-at-a-time reads.
	 *
	 * @param ackIndex where the response's ACK is in the buffer: after the data
	 *            packet, or 0 if there is none
	 */
	private void processInstreamResponseWhileStreaming(int ackIndex) {
		byte[] allBytes = mByteArrayOutputStream.toByteArray();
		int responseCommandIndex = ackIndex+2;
		if(allBytes.length<=responseCommandIndex){
			return; //wait for the response opcode
		}
		byte inStreamResponseCommand = allBytes[responseCommandIndex];

		int responseDataIndex = responseCommandIndex+1;
		int responseDataLength;
		if(inStreamResponseCommand==DIR_RESPONSE){
			if(allBytes.length<=responseDataIndex){
				return; //wait for the length of the directory name
			}
			responseDataLength = 1+(allBytes[responseDataIndex]&0xFF);
		}
		else if(inStreamResponseCommand==STATUS_RESPONSE){
			responseDataLength = isSupportedUSBPluggedInStatus()? 2:1;
		}
		else if(inStreamResponseCommand==VBATT_RESPONSE){
			responseDataLength = 3;
		}
		else {
			printLogDataForDebugging("IN STREAM: unknown response " + btCommandToString(inStreamResponseCommand));
			discardFirstBufferByte();
			return;
		}
		int frameLength = responseDataIndex+responseDataLength+mBtCommsCrcModeCurrent.getNumCrcBytes();
		if(allBytes.length<frameLength){
			return; //wait for the rest of the response and its CRC
		}

		//Firstly handle the in-stream response
		consolePrintLn("In-stream received = " + btCommandToString(inStreamResponseCommand));
		byte[] responseData = Arrays.copyOfRange(allBytes, responseDataIndex, responseDataIndex+responseDataLength);
		if(inStreamResponseCommand==DIR_RESPONSE){
			printLogDataForDebugging("IN STREAM: DIR_RESPONSE");
			mDirectoryName = new String(responseData, 1, responseData.length-1);
			printLogDataForDebugging("Directory Name = " + mDirectoryName);
		}
		else if(inStreamResponseCommand==STATUS_RESPONSE){
			printLogDataForDebugging("IN STREAM: STATUS_RESPONSE");
			parseStatusByte(responseData);

			if (!isSupportedRtcStateInStatus()) {
				if (!mIsSensing && !isInitialised()) {
					writeRealTimeClock();
				}
			} else {
				//New case to make sure RTC is set if it hasn't been already
				if (!isSDLogging() && (!isInitialised() || !mIsRtcSet)) {
					writeRealTimeClock();
				}
			}
			eventLogAndStreamStatusChanged(mCurrentCommand);
		}
		else {
			printLogDataForDebugging("IN STREAM: VBATT_RESPONSE");
			ShimmerBattStatusDetails battStatusDetails = new ShimmerBattStatusDetails(((responseData[1] & 0xFF) << 8) + (responseData[0] & 0xFF), responseData[2]);
			setBattStatusDetails(battStatusDetails);
			printLogDataForDebugging("Battery Status:"
					+ "\tVoltage=" + battStatusDetails.getBattVoltageParsed()
					+ "\tCharging status=" + battStatusDetails.getChargingStatusParsed()
					+ "\tBatt %=" + battStatusDetails.getEstimatedChargePercentageParsed());
		}

		//Then handle the data packet, and clear the packet, the response and its CRC
		if(ackIndex>0){
			processDataPacket(allBytes);
		}
		clearSingleDataPacketFromBuffers(allBytes, frameLength);
		mUnqueuedRepliesAwaited.remove(Byte.valueOf(inStreamResponseCommand));

		//Last, complete the queued command in flight if this is its reply. While
		//streaming, an in-stream response is not handled elsewhere.
		if(isReplyToCommandInFlight(inStreamResponseCommand)){
			stopTimerCheckForAckOrResp(); //cancel the ack timer
			mWaitForResponse=false;
			mWaitForAck=false;
			if(getListofInstructions().size()>0){
				removeInstruction(0);
			}
			mTransactionCompleted=true;
			setInstructionStackLock(false);
		}
	}

	/**
	 * Whether an in-stream response answers the queued command in flight. Not
	 * every one does. While streaming, readBattery() and readStatusLogAndStream()
	 * write their commands straight to the socket rather than queue them, and the
	 * firmware pushes its status unprompted: on a dock, an undock, the user
	 * button, a trial-duration expiry or a low-battery stop. A response's leading
	 * ACK is not the ACK of the command in flight, so a reply is matched to its
	 * command by response opcode (log-and-stream-common
	 * docs/SHIMMER3_BT_COMMUNICATION_PROTOCOL.md section 5.4).
	 */
	private boolean isReplyToCommandInFlight(byte inStreamResponseCommand) {
		BtCommandDetails commandDetails = mBtGetCommandMap.get(mCurrentCommand);
		return mWaitForAck && commandDetails!=null && commandDetails.expectedResponse==inStreamResponseCommand;
	}

	/**
	 * Handles an ACK at the very start of the buffer, with no data packet before
	 * it. The unit sends one when it answers while its data packets are paused, as
	 * they are for about 100 ms while it closes its SD file after
	 * STOP_LOGGING_ONLY_COMMAND (DEV-1291). processPacket() only looks for an ACK
	 * after a data packet, so it threw such a reply away a byte at a time. The
	 * reply to an unqueued read was lost; a queued command timed out, and the
	 * timeout dropped every queued instruction.
	 * <p>
	 * Android meets one outside the pause too: readBattery() and
	 * readStatusLogAndStream() write their reads straight to the socket, so the
	 * ACK of a queued command can come straight after a read's reply, and a read
	 * can go out in the pause without a link CRC as well (processPacket() then
	 * leaves its reply here).
	 * <p>
	 * It is taken only while a reply is due, and only when the bytes after it are
	 * that reply: the in-stream reply to the queued GET command in flight, or to a
	 * read written straight to the socket (FF 8A, then the response opcode), or
	 * for the queued SET command in flight, a bare ACK. With a link CRC, a bare
	 * ACK's own CRC must check out; without one, it must be followed by a data
	 * packet and then the start of the next frame, as processPacket() checks a
	 * packet. A 0xFF data byte the parser resyncs onto is therefore not taken for
	 * one.
	 *
	 * @return true while the bytes at the start of the buffer are taken, or may
	 *         still turn out to be such an ACK
	 */
	private boolean processAckAtStartOfBuffer() {
		if(!mWaitForAck && mUnqueuedRepliesAwaited.isEmpty()){
			return false;
		}
		byte[] allBytes = mByteArrayOutputStream.toByteArray();
		if(allBytes.length==0 || allBytes[0]!=ACK_COMMAND_PROCESSED){
			return false;
		}
		if(allBytes.length==1){
			return true; //wait for what follows the ACK
		}

		//An in-stream reply that is due
		if(isSupportedInStreamCmds() && allBytes[1]==INSTREAM_CMD_RESPONSE){
			if(allBytes.length==2){
				return true; //wait for the response opcode
			}
			if(!isReplyToCommandInFlight(allBytes[2]) && !mUnqueuedRepliesAwaited.contains(allBytes[2])){
				return false;
			}
			printLogDataForDebugging("ACK RECEIVED IN STREAM, with no data packet before it");
			processInstreamResponseWhileStreaming(0);
			return true;
		}

		//A bare ACK to the SET command in flight
		if(!mWaitForAck || !isKnownSetCommand(mCurrentCommand)){
			return false;
		}
		int numCrcBytes = mBtCommsCrcModeCurrent.getNumCrcBytes();
		if(mBtCommsCrcModeCurrent!=BT_CRC_MODE.OFF){
			for(int i=1;i<allBytes.length && i<=numCrcBytes;i++){
				if(allBytes[i]!=BARE_ACK_CRC[i-1]){
					return false;
				}
			}
			if(allBytes.length<1+numCrcBytes){
				return true; //wait for the rest of the ACK's CRC
			}
		}
		else {
			int nextFrameIndex = 1+getPacketSizeWithCrc()+1;
			if(allBytes[1]!=DATA_PACKET){
				return false;
			}
			if(allBytes.length<=nextFrameIndex){
				return true; //wait for the data packet after the ACK, and the start of the frame after that
			}
			if(allBytes[nextFrameIndex]!=DATA_PACKET && allBytes[nextFrameIndex]!=ACK_COMMAND_PROCESSED){
				return false;
			}
		}
		clearSingleDataPacketFromBuffers(allBytes, 1+numCrcBytes); //clear the ACK and its CRC
		processAckWhileStreaming();
		return true;
	}

	/**
	 * Handles a NACK at the very start of the buffer, with no data packet before
	 * it: the queued command in flight refused (DEV-1431). It arrives there for the
	 * reasons an ACK does (see processAckAtStartOfBuffer()). readBattery() and
	 * readStatusLogAndStream() write their reads straight to the socket, and the
	 * firmware queues its replies in order at whatever packet boundary it reaches
	 * (log-and-stream-common docs/SHIMMER3_BT_COMMUNICATION_PROTOCOL.md section
	 * 6.3), so a refused log start's NACK can come straight after a read's reply.
	 * The unit's data packets are also paused for about 100 ms after
	 * STOP_LOGGING_ONLY_COMMAND (DEV-1291). processPacket() only looks for a NACK
	 * after a data packet, so it threw this one away. The ACK timer then took
	 * START_LOGGING_ONLY_COMMAND for started, the false success DEV-1431 is
	 * about.
	 * <p>
	 * It is taken only while a queued command waits for its ACK, and only when the
	 * bytes after it are a bare NACK's: with a link CRC, its CRC (C5, or C5 56);
	 * without one, a data packet and then the start of the next frame, as for a
	 * bare ACK. A 0xFE data byte the parser resyncs onto is therefore not taken
	 * for one.
	 *
	 * @return true while the bytes at the start of the buffer are taken, or may
	 *         still turn out to be such a NACK
	 */
	private boolean processNackAtStartOfBuffer() {
		if(!mWaitForAck){
			return false;
		}
		byte[] allBytes = mByteArrayOutputStream.toByteArray();
		if(allBytes.length==0 || allBytes[0]!=NACK_COMMAND_PROCESSED){
			return false;
		}
		int numCrcBytes = mBtCommsCrcModeCurrent.getNumCrcBytes();
		if(mBtCommsCrcModeCurrent!=BT_CRC_MODE.OFF){
			for(int i=1;i<allBytes.length && i<=numCrcBytes;i++){
				if(allBytes[i]!=BARE_NACK_CRC[i-1]){
					return false;
				}
			}
			if(allBytes.length<1+numCrcBytes){
				return true; //wait for the rest of the NACK's CRC
			}
		}
		else {
			if(allBytes.length==1){
				return true; //wait for what follows the NACK
			}
			int nextFrameIndex = 1+getPacketSizeWithCrc()+1;
			if(allBytes[1]!=DATA_PACKET){
				return false;
			}
			if(allBytes.length<=nextFrameIndex){
				return true; //wait for the data packet after the NACK, and the start of the frame after that
			}
			if(allBytes[nextFrameIndex]!=DATA_PACKET && allBytes[nextFrameIndex]!=ACK_COMMAND_PROCESSED
					&& allBytes[nextFrameIndex]!=NACK_COMMAND_PROCESSED){
				return false;
			}
		}
		printLogDataForDebugging("NACK RECEIVED IN STREAM, with no data packet before it");
		clearSingleDataPacketFromBuffers(allBytes, 1+numCrcBytes); //clear the NACK and its CRC
		processNackFromCommand();
		return true;
	}


	@Override
	protected void processWhileStreaming() {
		byte[] byteBuffer = readBytes(availableBytes());
		if(byteBuffer!=null){
			try {
				if (byteBuffer.length>0) {
					//consolePrintLn("Byte Array Size put in : " + byteBuffer.length);
					mByteArrayOutputStream.write(byteBuffer);
				}
			} catch (IOException e) {
				throw new RuntimeException(e);
			}
			//Everytime a byte is received the timestamp is taken
			if(mEnablePCTimeStamps) {
				for (int index:byteBuffer) {
					mListofPCTimeStamps.add(System.currentTimeMillis());
				}
			}
		}
		else {
			printLogDataForDebugging("readbyte null");
		}

		while(true){
			int size = mByteArrayOutputStream.size();
			if(processAckAtStartOfBuffer() || processNackAtStartOfBuffer()){
				if(size == mByteArrayOutputStream.size()){
					break; //wait for the rest of the ACK's or NACK's frame
				}
				continue;
			}
			//If there is a full packet and the subsequent sequence number of following packet
			if(size<getPacketSizeWithCrc()+2){ // +2 because there are two acks
				break;
			}
			processPacket();
			if (size == mByteArrayOutputStream.size()){
				consolePrintLn("processWhileStreaming: Leaving while loop");
				break;
			}
		}
	}

	/**this is to clear the buffer
	 *
	 */
	@Override
	protected void clearSerialBuffer() {
		startTimerCheckForSerialPortClear();
		byte[] buffer = new byte[0];
		while (availableBytes() != 0) {
//			int available = availableBytes();
			if (bytesAvailableToBeRead()) {
				//AA-283 : the clearing of the serial bytes , is too slow when streaming 1024Hz (e.g. exg test)
				buffer = readBytes(availableBytes());

				if (mSerialPortReadTimeout) {
					break;
				}
			}
		}

		if (buffer.length > 0) {
			String msg = "Clearing Buffer:\t\t" + UtilShimmer.bytesToHexStringWithSpacesFormatted(buffer);
			printLogDataForDebugging(msg);
		}

		stopTimerCheckForSerialPortClear();
	}

	/**
	 * Write to the ConnectedThread in an unsynchronized manner. If the connection has
	 * already been stopped, the bytes are dropped and logged, as a failed write is.
	 * @param out The bytes to write
	 * @see ConnectedThread write(byte[])
	 */
	public void write(byte[] out) {
		// stop() can null mConnectedThread on another thread at any point, e.g. while the
		// IO thread sleeps before sending a queued command, so read it once (DEV-1372)
		ConnectedThread connectedThread = mConnectedThread;
		if (connectedThread == null) {
			Log.d(mClassName, "Command NOT transmitted, not connected: " + mMyBluetoothAddress + "; Command Issued: " + mCurrentCommand );
			return;
		}
		connectedThread.write(out);
	}

	/**
	 * Indicate that the connection attempt failed and notify the UI Activity.
	 */
	private void connectionFailed() {
		setBluetoothRadioState(BT_STATE.DISCONNECTED);
		mIsInitialised = false;
		// Send a failure message back to the Activity
		//TODO: Delete this...
		//Message msg = mHandler.obtainMessage(MESSAGE_TOAST);
		Bundle bundle = new Bundle();
		bundle.putString(TOAST, "Unable to connect device");
		sendMsgToHandlerList(MESSAGE_TOAST, bundle);
//		msg.setData(bundle);
//		mHandler.sendMessage(msg);
	}

	/**
	 * Indicate that the connection was lost and notify the UI Activity.
	 */
	protected void connectionLost() {
		stopPingTask();
		if (mIOThread != null) {
			mIOThread.stop = true;
			mIOThread = null;
			if(mUseProcessingThread){
			mPThread.stop =true;
			mPThread = null;
			}
			
		}
		setBluetoothRadioState(BT_STATE.DISCONNECTED);
		mIsInitialised = false;
		// Send a failure message back to the Activity
		//TODO: Delete this...
		//Message msg = mHandler.obtainMessage(MESSAGE_TOAST);
		Bundle bundle = new Bundle();
		bundle.putString(TOAST, "Device connection was lost");
		sendMsgToHandlerList(MESSAGE_TOAST, bundle);
//		msg.setData(bundle);
//		mHandler.sendMessage(msg);
	}

	/**
	 * This thread runs while attempting to make an outgoing connection
	 * with a device. It runs straight through; the connection either
	 * succeeds or fails.
	 */
	private class ConnectThread extends Thread {
		private final BluetoothSocket mmSocket;
		private final BluetoothDevice mmDevice;

		public ConnectThread(BluetoothDevice device) {
			mmDevice = device;
			BluetoothSocket tmp = null;
			Log.d(mClassName,"Start of Default ConnectThread");
			// Get a BluetoothSocket for a connection with the
			// given BluetoothDevice
			try {
				//tmp = device.createInsecureRfcommSocketToServiceRecord(mSPP_UUID);
				tmp = device.createRfcommSocketToServiceRecord (mSPP_UUID); // If your device fails to pair try: device.createInsecureRfcommSocketToServiceRecord(mSPP_UUID)
			} catch (IOException e) {
				connectionLost();
				
			}
			mmSocket = tmp;
		}

		public void run() {
			System.out.println("initialize process 1) start connecting thread");
			setName("ConnectThread");

			// Always cancel discovery because it will slow down a connection
			mAdapter.cancelDiscovery();

			try {
				// Connect the device through the socket. This will block
				// until it succeeds or throws an exception
				mmSocket.connect();
			} catch (IOException connectException) {
				connectionFailed();
				// Unable to connect; close the socket and get out
				try {
					mmSocket.close();
				} catch (IOException closeException) { }
				return;
			}
			// Reset the ConnectThread because we're done
			synchronized (Shimmer.this) {
				mConnectThread = null;
			}
			// Start the connected thread
			connected(mmSocket);
		}

		public void cancel() {
			try {
				mmSocket.close();
			} catch (IOException e) { }
		}
	}
	//arduino
	private class ConnectThreadArduino extends Thread {

		//private static final String TAG = "ConnectThread";
		private final UUID SPP_UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

		private final RemoteDevice mDevice;
		private BtSocket mSocket;
		Shimmer shimmer;
		public ConnectThreadArduino(RemoteDevice device, Shimmer shimmer) {
			this.shimmer = shimmer;
			mDevice = device;
			Log.d(mClassName," Start of ArduinoConnectThread");
		}

		public void run() {
			try {
				boolean isPaired = false;

				try {
					isPaired = mDevice.ensurePaired();


				}
				catch (RuntimeException re){
					re.printStackTrace();
				}

				//add a timer to wait for the user to pair the device otherwise quit
				if (!isPaired){
					Thread.sleep(10000);
					isPaired = mDevice.ensurePaired();
				}

				if (!isPaired){
					Log.d(mClassName, "not paired!");
					connectionFailed();


				}
				else {
					Log.d(mClassName, "is paired!");
					// Let main thread do some stuff to render UI immediately
					//Thread.yield();
					// Get a BluetoothSocket to connect with the given BluetoothDevice
					try {
						mSocket = mDevice.openSocket(SPP_UUID);
					} catch (Exception e) {
						Log.d(mClassName, "Connection via SDP unsuccessful, try to connect via port directly");
						// 1.x Android devices only work this way since SDP was not part of their firmware then
						mSocket = mDevice.openSocket(1);
						//connectionFailed();
						Log.d(mClassName, "I am here");
					}

					// Do work to manage the connection (in a separate thread)
					Log.d(mClassName, "Going to Manage Socket");
					if (shimmer.getState() != BT_STATE.DISCONNECTED){
						Log.d(mClassName, "ManagingSocket");
						manageConnectedSocket(mSocket);
					}
				}
			}

			catch (Exception e) {
				Log.d(mClassName,"Connection Failed");
				//sendConnectionFailed(mDevice.getAddress());
				connectionFailed();
				e.printStackTrace();
				if (mSocket != null)
					try {
						mSocket.close();
						Log.d(mClassName,"Arduinothreadclose");
					} catch (IOException e1) {}

				return;
			}
		}

		/** Will cancel an in-progress connection, and close the socket */
		@SuppressWarnings("unused")
		public void cancel() {
			try {
				if (mSocket != null) mSocket.close();
				//sendConnectionDisconnected(mDevice.getAddress());
			} 
			catch (IOException e) { Log.e("Shimmer", "cannot close socket to " + mDevice.getAddress()); }
		}

		private void manageConnectedSocket(BtSocket socket){
			//	    	Logger.d(TAG, "connection established.");
			// pass the socket to a worker thread
			String address = mDevice.getAddress();
			mConnectedThread = new ConnectedThread(socket, address);
			Log.d(mClassName, "ConnectedThread is about to start");
			mIOThread = new IOThread();
			mIOThread.start();
			if(mUseProcessingThread){
			mPThread = new ProcessingThread();
			mPThread.start();
			}
			// Send the name of the connected device back to the UI Activity
			mMyBluetoothAddress = mDevice.getAddress();
			//TODO: Delete this...
//			Message msg = mHandler.obtainMessage(Shimmer.MESSAGE_DEVICE_NAME);
//			mHandler.sendMessage(msg);
			sendMsgToHandlerList(Shimmer.MESSAGE_DEVICE_NAME);
			// Send the name of the connected device back to the UI Activity
			while(!mIOThread.isAlive()){}; 
			Log.d(mClassName, "alive!!");
			//shimmer.setState(BT_STATE.CONNECTED);
			//startStreaming();
			initialize();
		}
	}




	/**
	 * This thread runs during a connection with a remote device.
	 * It handles all incoming and outgoing transmissions.
	 */
	private class ConnectedThread{
		private BluetoothSocket mmSocket=null;

		private BtSocket mSocket=null;
		
		public ConnectedThread(BluetoothSocket socket) {

			mmSocket = socket;
			InputStream tmpIn = null;
			OutputStream tmpOut = null;

			// Get the BluetoothSocket input and output streams
			try {
				tmpIn = socket.getInputStream();
				tmpOut = socket.getOutputStream();
			} catch (IOException e) {
				connectionLost();
			}

			//mInStream = new BufferedInputStream(tmpIn);
			mInStream = new DataInputStream(tmpIn);
			mmOutStream = tmpOut;
		}

		public ConnectedThread(BtSocket socket, String address) {
			mSocket = socket;
			//this.mAddress = address;
			InputStream tmpIn = null;
			OutputStream tmpOut = null;

			// Get the input and output streams, using temp objects because
			// member streams are final
			try {
				tmpIn = socket.getInputStream();
				tmpOut = socket.getOutputStream();
			} catch (Exception e) { Log.d(mClassName,"Connected Thread Error");
			connectionLost();}

			//mInStream = new BufferedInputStream(tmpIn);
			mInStream = new DataInputStream(tmpIn);
			mmOutStream = tmpOut;

		}

		/**
		 *The received packets are processed here 
		 */
	
		/**
		 * Write to the connected OutStream.
		 * @param buffer  The bytes to write
		 */
		private void write(byte[] buffer) {
			try {
				mmOutStream.write(buffer);
				Log.d(mClassName, "Command transmitted: " + mMyBluetoothAddress + "; Command Issued: " + mCurrentCommand );

			} catch (IOException e) {
				Log.d(mClassName, "Command NOT transmitted: " + mMyBluetoothAddress + "; Command Issued: " + mCurrentCommand );
			}
		}

		public void cancel() {
			if(mInStream != null) {
				try {
					mInStream.close();
				} catch (IOException e) {}
			}
			if(mmOutStream != null) {
				try {
					mmOutStream.close();
				} catch (IOException e) {}
			}
			if(mmSocket != null) {
				try {
					if (mBluetoothLib==0){
						mmSocket.close();
					}	else {
						mSocket.close();
					}
				} catch (IOException e) {}
			}
		}
	}





	@Override
	protected void inquiryDone() {
		//TODO: Delete this...
//		Message msg = mHandler.obtainMessage(MESSAGE_TOAST);
		Bundle bundle = new Bundle();
		bundle.putString(TOAST, "Inquiry done for device-> " + mMyBluetoothAddress);
		sendMsgToHandlerList(MESSAGE_TOAST, bundle);
//		msg.setData(bundle);
//		mHandler.sendMessage(msg);
		isReadyForStreaming();
	}   

	@Override
	protected void isReadyForStreaming(){
		//TODO: Delete this...
//		Message msg = mHandler.obtainMessage(MESSAGE_TOAST);
		Bundle bundle = new Bundle();
		bundle.putString(TOAST, "Device " + mMyBluetoothAddress +" is ready for Streaming");
		sendMsgToHandlerList(MESSAGE_TOAST, bundle);
//		msg.setData(bundle);
//		mHandler.sendMessage(msg);
		if (mIsInitialised == false){
			//only do this during the initialization process to indicate that it is fully initialized, dont do this for a normal inqiuiry
			mIsInitialised = true;
		}
		if(isSDLogging()){
			if (mIsInitialised){
				setBluetoothRadioState(BT_STATE.SDLOGGING);
			} else {
				setBluetoothRadioState(BT_STATE.CONNECTED);
			}
		} else {
			setBluetoothRadioState(BT_STATE.CONNECTED);
		}
		CallbackObject callBackObject = new CallbackObject(ShimmerBluetooth.NOTIFICATION_SHIMMER_FULLY_INITIALIZED, getMacId(), getComPort());
		sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_NOTIFICATION_MESSAGE, callBackObject);
		sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, -1, -1,
				new ObjectCluster(mShimmerUserAssignedName, getBluetoothAddress(), mBluetoothRadioState));
		//TODO: Delete this...
		//mHandler.obtainMessage(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, -1, -1, new ObjectCluster(mShimmerUserAssignedName,getBluetoothAddress(),mBluetoothRadioState)).sendToTarget();
		Log.d(mClassName,"Shimmer " + mMyBluetoothAddress +" Initialization completed and is ready for Streaming");
		if(mAutoStartStreaming){
			try {
				startStreaming();
			} catch (ShimmerException e) {
				connectionLost();
				e.printStackTrace();
			}
		}
	}

	protected void isNowStreaming() {
		mUnqueuedRepliesAwaited.clear(); //from an earlier stream, so not due on this one
		//TODO: Delete this...
//		Message msg = mHandler.obtainMessage(MESSAGE_TOAST);
		Bundle bundle = new Bundle();
		bundle.putString(TOAST, "Device " + mMyBluetoothAddress + " is now Streaming");
		sendMsgToHandlerList(MESSAGE_TOAST, bundle);
//		msg.setData(bundle);
//		mHandler.sendMessage(msg);
		Log.d(mClassName,"Shimmer " + mMyBluetoothAddress +" is now Streaming");
		if (isSDLogging()){
			setBluetoothRadioState(BT_STATE.STREAMING_AND_SDLOGGING);
			
		} else{
			setBluetoothRadioState(BT_STATE.STREAMING);
				
		}
		CallbackObject callBackObject = new CallbackObject(ShimmerBluetooth.NOTIFICATION_SHIMMER_START_STREAMING, getMacId(), getComPort());
		sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_NOTIFICATION_MESSAGE, callBackObject);
		sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, MSG_STATE_STREAMING, -1,
				new ObjectCluster(mShimmerUserAssignedName, getBluetoothAddress(), mBluetoothRadioState));
		//TODO: Delete this...
		//mHandler.obtainMessage(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, MSG_STATE_STREAMING, -1, new ObjectCluster(mShimmerUserAssignedName,getBluetoothAddress(),mBluetoothRadioState)).sendToTarget();

		startPingTask(); //keep Android from putting the link into sniff mode (DEV-1695)
	}

	/*
	 * Set and Get Methods
	 * */    
//	public void setContinuousSync(boolean continousSync){
//		mContinousSync=continousSync;
//	}

	public boolean getStreamingStatus(){
		return mIsStreaming;
	}

	


	/**
	 * This returns the variable mTransactionCompleted which indicates whether the Shimmer device is in the midst of a command transaction. True when no transaction is taking place. This is deprecated since the update to a thread model for executing commands
	 * @return mTransactionCompleted
	 */
	public boolean getInstructionStatus()
	{	
		boolean instructionStatus=false;
		if (mTransactionCompleted == true) {
			instructionStatus=true;
		} else {
			instructionStatus=false;
		}
		return instructionStatus;
	}


	@Override
	protected void sendStatusMsgPacketLossDetected() {
		//TODO: Delete this...
		//mHandler.obtainMessage(Shimmer.MESSAGE_PACKET_LOSS_DETECTED,  new ObjectCluster(mShimmerUserAssignedName,getBluetoothAddress())).sendToTarget();
		sendMsgToHandlerListTarget(Shimmer.MESSAGE_PACKET_LOSS_DETECTED,
				new ObjectCluster(mShimmerUserAssignedName, getBluetoothAddress()));
	}
	



	@Override
	protected boolean bytesAvailableToBeRead() {
		
		try {
			if (mInStream.available()!=0){
				return true;
			} else {
			 return false;
			}
		} catch (IOException e) {
			// TODO Auto-generated catch block
			connectionLost();
			e.printStackTrace();
			return false;
		}
	}

	@Override
	protected int availableBytes() {
		try {
			return mInStream.available();
		} catch (IOException e) {
			// TODO Auto-generated catch block
			connectionLost();
			e.printStackTrace();
			return 0;
		}
	}

	

	@Override
	protected void writeBytes(byte[] data) {
		
		write(data);
	}

	/*
	public byte[] readBytes(int numberofBytes){
		  byte[] b = new byte[numberofBytes];  
		  try{

			   int timeoutMillis = 500;
			   int bufferOffset = 0;
			   long maxTimeMillis = System.currentTimeMillis() + timeoutMillis;
			   while (System.currentTimeMillis() < maxTimeMillis && bufferOffset < b.length && mState!=STATE_NONE) {
			    int readLength = java.lang.Math.min(mInStream.available(),b.length-bufferOffset);
			    // can alternatively use bufferedReader, guarded by isReady():
			    int readResult = mInStream.read(b, bufferOffset, readLength);
			    if (readResult == -1) break;
			    bufferOffset += readResult;
		   }
			   return b;
		  } catch (IOException e) {
		   // TODO Auto-generated catch block
			   connectionLost();
			   e.printStackTrace();
			   return b;
		  }
	}*/
	
	@Override
	protected byte[] readBytes(int numberofBytes) {
		
		byte[] b = new byte[numberofBytes];
		try {
			//mIN.read(b,0,numberofBytes);
			mInStream.readFully(b,0,numberofBytes);
			return(b);
		} catch (IOException e) {
			connectionLost();
			System.out.println("Connection Lost");
			e.printStackTrace();
		}
			
			
		return null;
	}

	@Override
	protected byte readByte() {
		byte[] tb = new byte[1];
		try {
			//mInStream.read(tb,0,1);
			mInStream.readFully(tb,0,1);
			return tb[0];
		} catch (IOException e) {
			// TODO Auto-generated catch block
			connectionLost();
			e.printStackTrace();
			return 0;
		}
	}

	@Override
	protected void dataHandler(ObjectCluster ojc) {
		// TODO: Delete this...
		//mHandler.obtainMessage(ShimmerBluetooth.MSG_IDENTIFIER_DATA_PACKET, ojc).sendToTarget();
		sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_DATA_PACKET, ojc);
	}

	@Override
	protected void sendStatusMSGtoUI(String smsg) {
		// TODO: Delete this...
//		Message msg = mHandler.obtainMessage(MESSAGE_TOAST);
		Bundle bundle = new Bundle();
		bundle.putString(TOAST, smsg);
		sendMsgToHandlerList(MESSAGE_TOAST, bundle);
//		msg.setData(bundle);
//		mHandler.sendMessage(msg);
	}

	@Override
	protected void printLogDataForDebugging(String msg) {
		
		Log.d(mClassName,msg);
	}

	@Override
	protected void hasStopStreaming() {
		startTimerReadStatus();
		//TODO: Delete out commented lines
//		Message msg = mHandler.obtainMessage(MESSAGE_TOAST);
		Bundle bundle = new Bundle();
		bundle.putString(TOAST, "Device " + mMyBluetoothAddress +" stopped streaming");
//		msg.setData(bundle);
		if (isSDLogging()){
			setBluetoothRadioState(BT_STATE.SDLOGGING);
		} else {
			setBluetoothRadioState(BT_STATE.CONNECTED);
		}

		sendMsgToHandlerList(MESSAGE_TOAST, bundle);
		CallbackObject callBackObject = new CallbackObject(ShimmerBluetooth.NOTIFICATION_SHIMMER_STOP_STREAMING, getMacId(), getComPort());
		sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_NOTIFICATION_MESSAGE, callBackObject);
		sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, MSG_STATE_STOP_STREAMING, -1,
				new ObjectCluster(mShimmerUserAssignedName, getBluetoothAddress(), mBluetoothRadioState));
		
	}

	protected void logAndStreamStatusChanged() {

		// While connecting, the connect sequence's own end (inquiryDone(), then
		// isReadyForStreaming()) moves CONNECTING to CONNECTED, or to SDLOGGING for a
		// unit that is logging. The sequence reads the status part way through, and if
		// that reply did it, the app would be told the unit is ready while the rest of
		// the sequence is still queued (DEV-1275). SDLOGGING also sets mIsInitialised.
		if(mBluetoothRadioState==BT_STATE.CONNECTING){
			return;
		}

//		if(mCurrentCommand==START_LOGGING_ONLY_COMMAND){
//			TODO this causing a problem Shimmer Bluetooth disconnects
//			setState(BT_STATE.SDLOGGING);
//		}
		if(mCurrentCommand==STOP_LOGGING_ONLY_COMMAND){
			//TODO need to query the Bluetooth connection here!
			if(mIsStreaming){
				setBluetoothRadioState(BT_STATE.STREAMING);
			}
			else if(mIsConnected){
				setBluetoothRadioState(BT_STATE.CONNECTED);
			}
			else{
				setBluetoothRadioState(BT_STATE.DISCONNECTED);
			}
		}
		else{
			if(mIsStreaming && isSDLogging()){
				setBluetoothRadioState(BT_STATE.STREAMING_AND_SDLOGGING);
			}
			else if(mIsStreaming){
				setBluetoothRadioState(BT_STATE.STREAMING);
			}
			else if(isSDLogging()){
				setBluetoothRadioState(BT_STATE.SDLOGGING);
			}
			else{
//				if(getBTState() == BT_STATE.INITIALISED){
//					
//				}
//				else if(getBTState() != BT_STATE.CONNECTED){
//					setState(BT_STATE.CONNECTED);
//				}
				setBluetoothRadioState(BT_STATE.CONNECTED);
				//TODO: Delete this...
//				mHandler.obtainMessage(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, -1, -1, new ObjectCluster(mShimmerUserAssignedName,getBluetoothAddress(),getBluetoothRadioState())).sendToTarget();

				if(mContinuousStateUpdates) {
					sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, -1, -1,
							new ObjectCluster(mShimmerUserAssignedName, getBluetoothAddress(), getBluetoothRadioState()));
				}
			}
		}
		
	
		
		/*
		int docked, sensing;
		
		if(isDocked())
			docked=1;
		else
			docked=0;
		
		if(isSensing())
			sensing=1;
		else
			sensing=0;
		
		mHandler.obtainMessage(Shimmer.MESSAGE_LOG_AND_STREAM_STATUS_CHANGED, docked, sensing).sendToTarget();
		Log.d(mClassName,"Shimmer " + mMyBluetoothAddress +" Status has changed. Docked: "+docked+" Sensing: "+sensing);
		*/
	}

	@Override
	protected void processMsgFromCallback(ShimmerMsg shimmerMSG) {
		

	}

	@Override
	protected void sendProgressReport(BluetoothProgressReportPerCmd pr) {
		// TODO: Delete this...
//		mHandler.obtainMessage(MESSAGE_PROGRESS_REPORT, pr).sendToTarget();
		sendMsgToHandlerListTarget(MESSAGE_PROGRESS_REPORT, pr);
	}
	
	public BT_STATE getState() {
		return mBluetoothRadioState;
	}
	
	@Override
	public boolean setBluetoothRadioState(BT_STATE state) {
		boolean changed = super.setBluetoothRadioState(state);

		if(mBluetoothRadioState==BT_STATE.CONNECTED){
			mIsConnected = true;
			mIsStreaming = false;
		} else if(mBluetoothRadioState==BT_STATE.SDLOGGING){
			mIsConnected = true;
			mIsInitialised = true;
			mIsStreaming = false;
		}
		else if(mBluetoothRadioState==BT_STATE.STREAMING){
			mIsStreaming = true;
		}		
		else if((mBluetoothRadioState==BT_STATE.DISCONNECTED)
				||(mBluetoothRadioState==BT_STATE.CONNECTION_LOST)
				||(mBluetoothRadioState==BT_STATE.CONNECTION_FAILED)){
			mIsConnected = false;
			mIsStreaming = false;
			mIsInitialised = false;
			unregisterDisconnectListener();
		}
		
		// Give the new state to the Handler so the UI Activity can update
		//TODO: Delete this...
//		mHandler.obtainMessage(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, -1, -1, new ObjectCluster(mShimmerUserAssignedName,getBluetoothAddress(),state)).sendToTarget();

		if(mContinuousStateUpdates) {
			sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, -1, -1,
					new ObjectCluster(mShimmerUserAssignedName, getBluetoothAddress(), state));
		}
		return changed;
	}

	public boolean isConnected(){
		return mIsConnected;
	}

	@Override
	public void disconnect(){
		this.stop();
	}

	@Override
	protected void startOperation(BT_STATE currentOperation) {
		

	}

	@Override
	protected void startOperation(BT_STATE currentOperation, int totalNumOfCmds) {
		

	}

	@Override
	protected void eventLogAndStreamStatusChanged(byte b) {
		logAndStreamStatusChanged();
	}

	@Override
	protected void batteryStatusChanged() {
		

	}

	@Override

	public ShimmerDevice deepClone() {

		try {
			ByteArrayOutputStream baos = new ByteArrayOutputStream();
			ObjectOutputStream oos = new ObjectOutputStream(baos);
			oos.writeObject(this);

			ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray());
			ObjectInputStream ois = new ObjectInputStream(bais);
			return (Shimmer) ois.readObject();
		} catch (IOException e) {
			e.printStackTrace();
			return null;
		} catch (ClassNotFoundException e) {
			e.printStackTrace();
			return null;
		}
	}

	@Override
	protected void interpretDataPacketFormat(Object object,
			COMMUNICATION_TYPE commType) {
	}

	@Override
	public void createConfigBytesLayout() {
		//TODO check this is ok
		mConfigByteLayout = new ConfigByteLayoutShimmer3(getFirmwareIdentifier(), getFirmwareVersionMajor(), getFirmwareVersionMinor(), getFirmwareVersionInternal(), getHardwareVersion());
	}

	protected void finishOperation(BT_STATE currentOperation) {

		

	}

	@Override
	protected void dockedStateChange() {
		

	}

	@Override
	public boolean doesSensorKeyExist(int sensorKey) {
		
		return false;
	}

	@Override
	public Set<Integer> getSensorIdsSet() {
		return super.getSensorIdsSet();
	}

	@Override
	public void readBattery() {
		if (isStreaming()) {
			mUnqueuedRepliesAwaited.add(VBATT_RESPONSE);
			writeBytes(new byte[]{GET_VBATT_COMMAND});
		} else {
			super.readBattery();
		}
	}

	@Override
	public void readStatusLogAndStream() {
		if (this.isSupportedInStreamCmds()) {
			if (isStreaming()) {
				mUnqueuedRepliesAwaited.add(STATUS_RESPONSE);
				writeBytes(new byte[]{GET_STATUS_COMMAND});
			} else {
				super.readStatusLogAndStream();
			}
		}

	}

//	@Override
//	protected void checkBatteryShimmer2r() {
//		if (!mWaitForAck) {	
//			if (mVSenseBattMA.getMean()<mLowBattLimit*1000) {
//				if (mCurrentLEDStatus!=1) {
//					writeLEDCommand(1);
//				}
//			} else if(mVSenseBattMA.getMean()>mLowBattLimit*1000+100) { //+100 is to make sure the limits are different to prevent excessive switching when the batt value is at the threshold
//				if (mCurrentLEDStatus!=0) {
//					writeLEDCommand(0);
//				}
//			}
//
//		}
//	}
//	
//	@Override
//	protected void checkBatteryShimmer3(){
//		if (!mWaitForAck){
//			if(mVSenseBattMA.getMean()<mLowBattLimit*1000){
//				if (mCurrentLEDStatus!=1) {
//					writeLEDCommand(1);
//				}
//			}
//			else if(mVSenseBattMA.getMean()>mLowBattLimit*1000+100){ //+100 is to make sure the limits are different to prevent excessive switching when the batt value is at the threshold
//				if (mCurrentLEDStatus!=0) {
//					writeLEDCommand(0);
//				}
//			}
//		}
//	}
	public void setRadio(BluetoothSocket socket){
		System.out.println("initialize process set radio");
		registerDisconnectListener();
		if (socket.isConnected()){
			setBluetoothRadioState(BT_STATE.CONNECTING);
			mMyBluetoothAddress = socket.getRemoteDevice().getAddress();
			connected(socket);
		}
	}

	private void sendMsgToHandlerList(int obtainMessage) {
		for(Handler handler : mHandlerList) {
			if (handler!=null) {
				Message msg = handler.obtainMessage(obtainMessage);
				handler.sendMessage(msg);
			}
		}
	}

	private void sendMsgToHandlerList(int obtainMessage, Bundle bundle) {
		for(Handler handler : mHandlerList) {
			if (handler != null) {
				Message msg = handler.obtainMessage(obtainMessage);
				msg.setData(bundle);
				handler.sendMessage(msg);
			}
		}
	}

	private void sendMsgToHandlerListTarget(int what, Object object) {
		for(Handler handler : mHandlerList) {
			if (handler!=null) {
				handler.obtainMessage(what, object).sendToTarget();
			}
		}
	}

	private void sendMsgToHandlerListTarget(int what, int arg1, int arg2, Object object) {
		for(Handler handler : mHandlerList) {
			if (handler!=null) {
				handler.obtainMessage(what, arg1, arg2, object).sendToTarget();
			}
		}
	}

	public void addHandler(Handler handler) {
		mHandlerList.add(handler);
	}

	/**
	 * If true, Handlers associated with this device will receive continuous status updates
	 * @param status
	 */
	public void setContinuousStateUpdates(boolean status) {

		mContinuousStateUpdates = status;

	}

	@Override
	public void stateHandler(Object obj){
		//sendMsgToHandlerListTarget(ShimmerBluetooth.MSG_IDENTIFIER_STATE_CHANGE, obj);
	}

	/*
	 * Streaming keep-alive (DEV-1695).
	 *
	 * Android puts a Bluetooth Classic link into sniff mode once the phone has
	 * written nothing to it for 5 s (a 495 ms sniff interval on the phones tested).
	 * Data arriving from the unit does not count, so a stream sniffs about every
	 * 5.5 s. The RN4678 accepts sniff and holds its data for up to about 0.9 s each
	 * time, and the unit loses samples while it does. A small write every 2 s keeps
	 * the link active. The RN42 refuses sniff, so it needs none, but a write costs
	 * it nothing either.
	 *
	 * The keep-alive is deliberately not limited to the RN4678. The cause is the
	 * phone's link policy, so any radio that accepts sniff is exposed, and a unit
	 * whose radio could not be identified would otherwise lose samples with no
	 * error.
	 *
	 * It runs on LogAndStream firmware only. BtStream gets none, so an RN4678 unit
	 * on BtStream can still lose samples to sniff: which command BtStream would
	 * take silently while streaming has not been checked.
	 */

	/** The default streaming keep-alive period: under half the phone's 5 s idle time */
	public static final long DEFAULT_STREAMING_KEEP_ALIVE_PERIOD_MS = 2000;

	/**
	 * DUMMY_COMMAND. Shimmer3 LogAndStream v1.00.013 and later, and Shimmer3R
	 * v1.00.046 and later, consume it with no reply and no side effect. Earlier
	 * firmware ACKs it, and a stray ACK while streaming completes whatever SET
	 * command is in flight, so it goes only to firmware that consumes it.
	 */
	private static final byte PING_BYTE = (byte) 0xB5;

	private volatile long mStreamingKeepAlivePeriodMs = DEFAULT_STREAMING_KEEP_ALIVE_PERIOD_MS;
	/** An array, so that deepClone() can still serialise this */
	private final Object mPingLock = new Object[0];
	private transient java.util.concurrent.ScheduledExecutorService pingExec;
	private transient java.util.concurrent.ScheduledFuture<?> pingTask;

	/**
	 * Sets how often the streaming keep-alive writes to the unit, to keep Android
	 * from putting the Bluetooth Classic link into sniff mode. Applies from the
	 * next stream, or straight away while streaming.
	 *
	 * @param periodMs the period in ms, or 0 to turn the keep-alive off. Android's
	 *            idle time is 5 s, so a period of 5000 ms or more lets the link
	 *            sniff anyway.
	 */
	public void setStreamingKeepAlivePeriodMs(long periodMs) {
		if (periodMs < 0) {
			throw new IllegalArgumentException("keep-alive period " + periodMs + " ms: use 0 to turn it off");
		}
		mStreamingKeepAlivePeriodMs = periodMs;
		synchronized (mPingLock) {
			if (pingExec != null) {
				stopPingTask();
				startPingTask();
			}
		}
	}

	/** @return the streaming keep-alive period in ms, 0 if it is off */
	public long getStreamingKeepAlivePeriodMs() {
		return mStreamingKeepAlivePeriodMs;
	}

	/** Whether this unit's firmware consumes DUMMY_COMMAND without replying */
	protected boolean isSupportedSilentDummyCommand() {
		return (getHardwareVersion() == ShimmerVerDetails.HW_ID.SHIMMER_3R
					&& isThisVerCompatibleWith(ShimmerVerDetails.FW_ID.LOGANDSTREAM, 1, 0, 46))
				|| (getHardwareVersion() == ShimmerVerDetails.HW_ID.SHIMMER_3
					&& isThisVerCompatibleWith(ShimmerVerDetails.FW_ID.LOGANDSTREAM, 1, 0, 13));
	}

	/**
	 * Starts the streaming keep-alive, if it is on and this unit has one. It runs
	 * until the stream stops or the connection does. Streaming starting calls it,
	 * through isNowStreaming().
	 */
	public void startPingTask() {
		long periodMs = mStreamingKeepAlivePeriodMs;
		if (periodMs <= 0 || getFirmwareIdentifier() != ShimmerVerDetails.FW_ID.LOGANDSTREAM) {
			return;
		}
		synchronized (mPingLock) {
			if (pingExec != null) {
				return;
			}
			pingExec = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
				// setThreadPriority(int) sets the calling thread's priority, so it is called on
				// the ping thread itself. Called here in the factory, it raised whichever thread
				// started the keep-alive: the IO thread, from isNowStreaming().
				Thread t = new Thread(() -> {
					android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO);
					r.run();
				}, "ShimmerPing");
				t.setDaemon(true);
				return t;
			});
			pingTask = pingExec.scheduleWithFixedDelay(this::streamingKeepAliveTick,
					periodMs, periodMs, java.util.concurrent.TimeUnit.MILLISECONDS);
		}
	}

	/** @return whether the streaming keep-alive is running */
	protected boolean isPingTaskRunning() {
		synchronized (mPingLock) {
			return pingExec != null;
		}
	}

	/** Stops the streaming keep-alive. A write already under way finishes. */
	public void stopPingTask() {
		synchronized (mPingLock) {
			if (pingTask != null) {
				pingTask.cancel(false);
				pingTask = null;
			}
			if (pingExec != null) {
				pingExec.shutdown();
				pingExec = null;
			}
		}
	}

	/**
	 * One write of the streaming keep-alive: DUMMY_COMMAND where the firmware
	 * consumes it silently, otherwise GET_STATUS_COMMAND, as
	 * readStatusLogAndStream() sends it while streaming.
	 */
	protected void streamingKeepAliveTick() {
		try {
			if (!isStreaming() || getFirmwareIdentifier() != ShimmerVerDetails.FW_ID.LOGANDSTREAM) {
				stopPingTask();
				return;
			}
			if (isSupportedSilentDummyCommand()) {
				writeBytes(new byte[]{PING_BYTE});
			}
			else if (isSupportedInStreamCmds()) {
				// A queued command in flight has just written to the link, and its
				// reply is easier to follow with nothing else on the way back
				if (mWaitForAck || mWaitForResponse) {
					return;
				}
				// One GET_STATUS reply awaited at a time. A late one still parses after
				// a data packet, where every in-stream response does.
				synchronized (mUnqueuedRepliesAwaited) {
					if (!mUnqueuedRepliesAwaited.contains(STATUS_RESPONSE)) {
						mUnqueuedRepliesAwaited.add(STATUS_RESPONSE);
					}
				}
				writeBytes(new byte[]{GET_STATUS_COMMAND});
			}
			else {
				stopPingTask();
			}
		} catch (Throwable e) {
			// A disconnect mid-write: the stream is over
			Log.d(mClassName, "Streaming keep-alive stopped: " + e);
			stopPingTask();
		}
	}

	@Override
	public void stopStreaming(){
		stopPingTask();
		super.stopStreaming();
	}
}
