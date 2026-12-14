package com.odzayrose.ai;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import com.wireguard.android.backend.GoBackend;
import com.wireguard.android.backend.Statistics;
import com.wireguard.android.backend.Tunnel;
import com.wireguard.config.Config;
import com.wireguard.config.Peer;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Optional;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Real WireGuard VPN via the official tunnel library (GoBackend).
 * The imported .conf (which contains a private key) is stored encrypted
 * with an AndroidKeyStore AES-GCM key, never in plain text.
 */
public final class VpnManager {
    public interface Listener {
        void onStateChanged(Tunnel.State state, String error);
    }

    private static VpnManager instance;

    private final Context appCtx;
    private GoBackend backend;
    private volatile Tunnel.State state = Tunnel.State.DOWN;
    private volatile boolean busy = false;
    private Listener listener;

    private final Tunnel tunnel = new Tunnel() {
        @Override public String getName() { return "nazamulti"; }
        @Override public void onStateChange(State newState) {
            state = newState;
            Listener l = listener;
            if (l != null) l.onStateChanged(newState, null);
        }
    };

    private VpnManager(Context ctx) {
        appCtx = ctx.getApplicationContext();
    }

    public static synchronized VpnManager get(Context ctx) {
        if (instance == null) instance = new VpnManager(ctx);
        return instance;
    }

    public void setListener(Listener l) { listener = l; }
    public Tunnel.State state() { return state; }
    public boolean isUp() { return state == Tunnel.State.UP; }
    public boolean isBusy() { return busy; }

    private GoBackend backend() {
        if (backend == null) backend = new GoBackend(appCtx);
        return backend;
    }

    // ---------- config storage (encrypted) ----------

    private File configFile() { return new File(appCtx.getFilesDir(), "vpn_config.enc"); }

    public boolean hasConfig() { return configFile().exists(); }

    /** Validates then stores. Throws with a readable message if invalid. */
    public void saveConfig(String text) throws Exception {
        Config.parse(new BufferedReader(new StringReader(text))); // validate first
        SecretKey key = getOrCreateKey();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] iv = cipher.getIV();
        byte[] enc = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
        String stored = Base64.encodeToString(iv, Base64.NO_WRAP) + "\n"
                + Base64.encodeToString(enc, Base64.NO_WRAP);
        try (FileOutputStream out = new FileOutputStream(configFile())) {
            out.write(stored.getBytes(StandardCharsets.UTF_8));
        }
    }

    public String loadConfigText() {
        try {
            File f = configFile();
            if (!f.exists()) return null;
            byte[] raw = new byte[(int) f.length()];
            try (FileInputStream in = new FileInputStream(f)) {
                int off = 0, n;
                while ((n = in.read(raw, off, raw.length - off)) > 0) off += n;
            }
            String[] parts = new String(raw, StandardCharsets.UTF_8).split("\n");
            byte[] iv = Base64.decode(parts[0], Base64.NO_WRAP);
            byte[] enc = Base64.decode(parts[1], Base64.NO_WRAP);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(enc), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public void removeConfig() {
        //noinspection ResultOfMethodCallIgnored
        configFile().delete();
    }

    public String endpoint() {
        try {
            String text = loadConfigText();
            if (text == null) return null;
            Config cfg = Config.parse(new BufferedReader(new StringReader(text)));
            for (Peer p : cfg.getPeers()) {
                Optional<com.wireguard.config.InetEndpoint> ep = p.getEndpoint();
                if (ep.isPresent()) return ep.get().getHost() + ":" + ep.get().getPort();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private SecretKey getOrCreateKey() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias("nazamulti_vpn")) {
            return ((KeyStore.SecretKeyEntry) ks.getEntry("nazamulti_vpn", null)).getSecretKey();
        }
        KeyGenerator gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder("nazamulti_vpn",
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return gen.generateKey();
    }

    // ---------- connect / disconnect ----------

    public void connect() {
        if (busy || isUp()) return;
        busy = true;
        new Thread(() -> {
            String error = null;
            try {
                String text = loadConfigText();
                if (text == null) throw new IllegalStateException("no config");
                Config cfg = Config.parse(new BufferedReader(new StringReader(text)));
                state = backend().setState(tunnel, Tunnel.State.UP, cfg);
            } catch (Exception e) {
                error = e.getMessage() != null ? e.getMessage() : e.toString();
                state = Tunnel.State.DOWN;
            }
            busy = false;
            Listener l = listener;
            if (l != null) l.onStateChanged(state, error);
        }, "vpn-connect").start();
    }

    public void disconnect() {
        if (busy) return;
        busy = true;
        new Thread(() -> {
            String error = null;
            try {
                state = backend().setState(tunnel, Tunnel.State.DOWN, null);
            } catch (Exception e) {
                error = e.getMessage() != null ? e.getMessage() : e.toString();
            }
            busy = false;
            Listener l = listener;
            if (l != null) l.onStateChanged(state, error);
        }, "vpn-disconnect").start();
    }

    /** @return {rxBytes, txBytes} or null */
    public long[] stats() {
        try {
            if (!isUp()) return null;
            Statistics s = backend().getStatistics(tunnel);
            if (s == null) return null;
            return new long[]{s.totalRx(), s.totalTx()};
        } catch (Exception e) {
            return null;
        }
    }

    /** True if any VPN (ours or another app's) is active on the device. */
    public static boolean systemVpnActive(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }
}
