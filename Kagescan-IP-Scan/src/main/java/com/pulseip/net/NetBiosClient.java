package com.pulseip.net;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class NetBiosClient {

    public record NetBiosInfo(String computerName, String workgroup, String macAddress) {
        public String toDisplayString() {
            StringBuilder sb = new StringBuilder();
            if (workgroup != null && !workgroup.isBlank()) {
                sb.append(workgroup).append('\\');
            }
            if (computerName != null && !computerName.isBlank()) {
                sb.append(computerName);
            }
            return sb.toString();
        }
    }

    private static final int NETBIOS_NS_PORT = 137;

    private static final byte[] NBSTAT_REQUEST = new byte[]{
            (byte) 0xA5, (byte) 0x5A,
            0x00, 0x00,
            0x00, 0x01,
            0x00, 0x00,
            0x00, 0x00,
            0x00, 0x00,
            0x20,

            'C', 'K', 'A', 'A', 'A', 'A', 'A', 'A',
            'A', 'A', 'A', 'A', 'A', 'A', 'A', 'A',
            'A', 'A', 'A', 'A', 'A', 'A', 'A', 'A',
            'A', 'A', 'A', 'A', 'A', 'A', 'A', 'A',
            0x00,
            0x00, 0x21,
            0x00, 0x01
    };

    private NetBiosClient() {
    }

    public static Optional<NetBiosInfo> query(InetAddress address, int timeoutMs) {
        if (address == null) {
            return Optional.empty();
        }
        int effectiveTimeout = Math.max(150, Math.min(timeoutMs, 2000));
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(effectiveTimeout);
            DatagramPacket request = new DatagramPacket(
                    NBSTAT_REQUEST, NBSTAT_REQUEST.length, address, NETBIOS_NS_PORT);
            socket.send(request);

            byte[] buffer = new byte[1024];
            DatagramPacket response = new DatagramPacket(buffer, buffer.length);
            socket.receive(response);

            return parseResponse(buffer, response.getLength());
        } catch (SocketTimeoutException e) {
            return Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    static Optional<NetBiosInfo> parseResponse(byte[] data, int length) {

        if (length < 57) {
            return Optional.empty();
        }
        int offset = 12;

        while (offset < length && data[offset] != 0) {
            if ((data[offset] & 0xC0) == 0xC0) {
                offset += 2;
                break;
            }
            offset += (data[offset] & 0xFF) + 1;
        }
        if (offset < length && data[offset] == 0) {
            offset++;
        }

        offset += 10;
        if (offset >= length) {
            return Optional.empty();
        }

        int numNames = data[offset] & 0xFF;
        offset++;

        String computerName = "";
        String workgroup = "";

        for (int i = 0; i < numNames && (offset + 18) <= length; i++) {
            String name = new String(data, offset, 15, StandardCharsets.US_ASCII).trim();
            int suffix = data[offset + 15] & 0xFF;
            int flags = ((data[offset + 16] & 0xFF) << 8) | (data[offset + 17] & 0xFF);
            boolean isGroup = (flags & 0x8000) != 0;

            if (!isGroup && suffix == 0x00 && computerName.isEmpty() && !name.isEmpty()) {
                computerName = name;
            } else if (!isGroup && suffix == 0x20 && computerName.isEmpty() && !name.isEmpty()) {
                computerName = name;
            } else if (isGroup && suffix == 0x00 && workgroup.isEmpty() && !name.isEmpty()) {
                workgroup = name;
            }
            offset += 18;
        }

        String mac = "";
        if (offset + 6 <= length) {
            byte[] macBytes = new byte[6];
            System.arraycopy(data, offset, macBytes, 0, 6);
            mac = NetworkUtils.normalizeMac(NetworkUtils.formatMac(macBytes));
        }

        if (computerName.isEmpty() && workgroup.isEmpty() && mac.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new NetBiosInfo(computerName, workgroup, mac));
    }
}

