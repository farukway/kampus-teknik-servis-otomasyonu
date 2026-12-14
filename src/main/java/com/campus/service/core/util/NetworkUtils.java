package com.campus.service.core.util;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;

/**
 * Java NetworkInterface kullanarak bilgisayarin gercek yerel Wi-Fi/LAN IPv4 adresini tespit eder.
 */
public final class NetworkUtils {
    private NetworkUtils() {}

    public static String detectLocalLanIp() {
        List<String> preferred192 = new ArrayList<>();
        List<String> otherPrivate = new ArrayList<>();

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            while (interfaces != null && interfaces.hasMoreElements()) {
                NetworkInterface nif = interfaces.nextElement();
                if (!nif.isUp() || nif.isLoopback() || nif.isVirtual()) {
                    continue;
                }
                String nameLower = (nif.getName() + " " + nif.getDisplayName()).toLowerCase();
                if (nameLower.contains("vmware") || nameLower.contains("virtualbox")
                        || nameLower.contains("hyper-v") || nameLower.contains("vethernet")
                        || nameLower.contains("docker") || nameLower.contains("wsl")
                        || nameLower.contains("loopback") || nameLower.contains("tailscale")
                        || nameLower.contains("zerotier") || nameLower.contains("hamachi")) {
                    continue;
                }

                Enumeration<InetAddress> addresses = nif.getInetAddresses();
                while (addresses.hasMoreElements()) {
                    InetAddress addr = addresses.nextElement();
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && addr.isSiteLocalAddress()) {
                        String ip = addr.getHostAddress();
                        if (ip.startsWith("192.168.")) {
                            // Wi-Fi veya Ethernet adaptoru oncelikli
                            if (nameLower.contains("wi-fi") || nameLower.contains("wlan") || nameLower.contains("wireless")) {
                                preferred192.add(0, ip);
                            } else {
                                preferred192.add(ip);
                            }
                        } else {
                            otherPrivate.add(ip);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        if (!preferred192.isEmpty()) {
            return preferred192.get(0);
        }
        if (!otherPrivate.isEmpty()) {
            return otherPrivate.get(0);
        }

        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            return "127.0.0.1";
        }
    }
}
