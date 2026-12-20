/*
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * DualSense packet layout based on DS5Dongle (Copyright awalol)
 * and yyusvf/ds5-bt-haptics, adapted for Controlify Senses.
 * Source included in META-INF/source/dev/senses/BluetoothReport.java.
 */
package dev.senses;

import java.util.Arrays;
import java.util.zip.CRC32;

/** One 512-frame interval at 48 kHz. Arrays belong to the writer thread. */
final class BluetoothReport {
    static final int FRAMES=512;
    private final byte[] control=new byte[142], motors=new byte[142], combined=new byte[398];
    private final CRC32 crc=new CRC32();
    private int seq, counter;

    private byte[] finish(byte[] packet) {
        packet[1]=(byte)(seq++ << 4);
        crc.reset();
        crc.update(0xa2);
        crc.update(packet,0,packet.length-4);
        long value=crc.getValue();
        for (int i=0;i<4;i++) packet[packet.length-4+i]=(byte)(value >>> (8*i));
        return packet;
    }

    byte[] initialize() {
        control[0]=0x32;
        control[2]=(byte)0x91;
        control[3]=1;
        control[4]=2;
        return finish(control);
    }

    byte[] frame(short[] quad,byte[] opus) {
        if (quad.length!=FRAMES*4 || (opus!=null && opus.length!=200))
            throw new IllegalArgumentException("Expected 512 quad frames and optional 200-byte Opus frame");
        byte[] packet=opus==null ? motors : combined;
        packet[0]=(byte)(opus==null ? 0x32 : 0x36);
        packet[2]=(byte)0x91;
        packet[3]=7;
        packet[4]=(byte)0xfe;
        Arrays.fill(packet,5,10,(byte)16);
        packet[10]=(byte)counter++;
        packet[11]=(byte)0x92;
        packet[12]=64;
        // Average each grip separately from 48 kHz down to signed 8-bit 3 kHz.
        for (int i=0;i<32;i++) {
            int left=0,right=0;
            for (int j=i*64;j<(i+1)*64;j+=4) {
                left+=quad[j+2];
                right+=quad[j+3];
            }
            packet[13+2*i]=sample(left);
            packet[14+2*i]=sample(right);
        }
        if (opus!=null) {
            packet[77]=(byte)0x93;
            packet[78]=(byte)opus.length;
            System.arraycopy(opus,0,packet,79,opus.length);
        }
        return finish(packet);
    }

    private static byte sample(int sum) {
        return (byte)Math.min(127,Math.round(sum/4096f));
    }
}
