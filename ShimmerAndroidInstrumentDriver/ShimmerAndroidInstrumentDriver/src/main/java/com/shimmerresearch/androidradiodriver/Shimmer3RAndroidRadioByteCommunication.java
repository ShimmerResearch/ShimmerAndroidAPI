package com.shimmerresearch.androidradiodriver;

import com.clj.fastble.BleManager;
import com.clj.fastble.callback.BleWriteCallback;
import com.clj.fastble.exception.BleException;
import com.shimmerresearch.driverUtilities.UtilShimmer;

import java.util.UUID;

public class Shimmer3RAndroidRadioByteCommunication extends VerisenseBleAndroidRadioByteCommunication{



    /**
     * Initialize a ble radio
     *
     * @param mac mac address of the verisense device e.g. d0:2b:46:3d:a2:bb
     */
    public Shimmer3RAndroidRadioByteCommunication(String mac) {
        super(mac);
        // Match the established Shimmer3R mapping used by Shimmer3BLEAndroid:
        // write to ...0101 (TX), notify from ...0102 (RX).
        TxID = "65333333-A115-11E2-9E9A-0800200CA101";
        RxID = "65333333-A115-11E2-9E9A-0800200CA102";
        ServiceID = "65333333-A115-11E2-9E9A-0800200CA100";
        sid = UUID.fromString(ServiceID);
        txid = UUID.fromString(TxID);
        rxid = UUID.fromString(RxID);
    }

    /**
     * Writes in pieces of at most {@link Shimmer3BLEAndroid#SHIMMER3R_MAX_WRITE} bytes: the IF820's
     * module firmware v1.4.16.16 never answers a write of 64 bytes or more (DEV-1645).
     */
    @Override
    public void writeBytes(byte[] bytes) {
        boolean split = Shimmer3BLEAndroid.splitForShimmer3R(true, bytes.length);
        BleManager.getInstance().write(mBleDevice, sid.toString(), txid.toString(), bytes, split, new BleWriteCallback() {
            @Override
            public void onWriteSuccess(int current, int total, byte[] justWrite) {
                System.out.println("Write Success " + UtilShimmer.bytesToHexStringWithSpacesFormatted(justWrite));
            }

            @Override
            public void onWriteFailure(BleException exception) {
                System.out.println("Write Fail");
            }
        });
    }
}
