package com.example.notes;

import android.content.Context;
import android.content.ContextWrapper;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.json.JSONObject;

// Exposed only to the bundled, isolated account WebView. The Android Keystore
// authorizes each individual cipher operation through BiometricPrompt.
final class SyncVault {
    private static final int STRONG = BiometricManager.Authenticators.BIOMETRIC_STRONG;
    private final WebView page;
    private final FragmentActivity activity;
    private BiometricPrompt prompt;
    private boolean closed;

    SyncVault(Context context, WebView page) {
        this.page = page;
        while (context instanceof ContextWrapper && !(context instanceof FragmentActivity)) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        activity = context instanceof FragmentActivity ? (FragmentActivity) context : null;
    }

    void close() {
        closed = true;
        if (prompt != null) prompt.cancelAuthentication();
        prompt = null;
    }

    private void reply(String id, String value) {
        if (!closed) page.evaluateJavascript("window['vault" + id + "']?.(" + JSONObject.quote(value) + ")", null);
    }

    // Availability is queried on the WebView bridge thread, without starting
    // a prompt. A cached key can still be removed after enrollment changes.
    @JavascriptInterface public String status(String slot) {
        if (activity == null) return "context";
        if (slot == null || !slot.matches("[a-f0-9]{64}")) return "";
        try {
            String alias = "scribbly.sync." + slot;
            if (new File(activity.getNoBackupFilesDir(), alias).exists()) {
                KeyStore store = KeyStore.getInstance("AndroidKeyStore");
                store.load(null);
                if (store.containsAlias(alias)) return "saved";
            }
            switch (BiometricManager.from(activity).canAuthenticate(STRONG)) {
                case BiometricManager.BIOMETRIC_SUCCESS: return "available";
                case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED: return "enroll";
                case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE: return "hardware";
                case BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE: return "busy";
                case BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED: return "update";
                default: return "";
            }
        } catch (Exception unavailable) { return "storage"; }
    }

    @JavascriptInterface public void request(String id, String action, String slot, String value) {
        if (id == null || !id.matches("[a-f0-9]{32}") || slot == null || !slot.matches("[a-f0-9]{64}")) return;
        page.post(() -> {
            if (closed || activity == null || prompt != null) { reply(id, ""); return; }
            try {
                run(id, action, "scribbly.sync." + slot, value);
            } catch (Exception unavailable) {
                prompt = null;
                reply(id, "");
            }
        });
    }

    private SecretKey makeKey(String alias) throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec.Builder spec = new KeyGenParameterSpec.Builder(alias,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true);
        if (Build.VERSION.SDK_INT >= 30) {
            spec.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
        }
        generator.init(spec.build());
        return generator.generateKey();
    }

    private void run(String id, String action, String alias, String value) throws Exception {
        AtomicFile file = new AtomicFile(new File(activity.getNoBackupFilesDir(), alias));
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if ("forget".equals(action)) {
            store.deleteEntry(alias);
            file.delete();
            reply(id, "ok");
            return;
        }
        boolean saved = file.getBaseFile().exists() && store.containsAlias(alias);
        int capability = BiometricManager.from(activity).canAuthenticate(STRONG);
        if (capability != BiometricManager.BIOMETRIC_SUCCESS) {
            reply(id, capability == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ? "enroll" : "");
            return;
        }
        boolean save = "save".equals(action);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        byte[] input;
        if (save && !saved && value != null && value.matches("[A-Za-z0-9+/]{43}=")) {
            input = Base64.decode(value, Base64.NO_WRAP);
            cipher.init(Cipher.ENCRYPT_MODE, makeKey(alias));
        } else if ("open".equals(action) && saved) {
            byte[] bytes = file.readFully();
            if (bytes.length != 12 + 32 + 16) { reply(id, ""); return; }
            cipher.init(Cipher.DECRYPT_MODE, store.getKey(alias, null), new GCMParameterSpec(128, bytes, 0, 12));
            input = Arrays.copyOfRange(bytes, 12, bytes.length);
        } else { reply(id, ""); return; }

        prompt = new BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationError(int error, CharSequence message) {
                Arrays.fill(input, (byte) 0);
                prompt = null;
                reply(id, "");
            }
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                prompt = null;
                try {
                    if (closed || result.getCryptoObject() == null || result.getCryptoObject().getCipher() != cipher) {
                        reply(id, ""); return;
                    }
                    cipher.updateAAD(alias.getBytes(StandardCharsets.UTF_8));
                    byte[] output = cipher.doFinal(input);
                    if (save) {
                        FileOutputStream stream = file.startWrite();
                        try {
                            stream.write(cipher.getIV());
                            stream.write(output);
                            file.finishWrite(stream);
                        } catch (Exception e) {
                            file.failWrite(stream);
                            throw e;
                        }
                        reply(id, "ok");
                    } else {
                        reply(id, Base64.encodeToString(output, Base64.NO_WRAP));
                        Arrays.fill(output, (byte) 0);
                    }
                } catch (Exception e) { reply(id, ""); }
                finally { Arrays.fill(input, (byte) 0); }
            }
        });
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
                .setTitle(save ? "Enable Scribbly device unlock" : "Unlock Scribbly sync")
                .setAllowedAuthenticators(STRONG).setNegativeButtonText("Cancel").build();
        prompt.authenticate(info, new BiometricPrompt.CryptoObject(cipher));
    }
}
