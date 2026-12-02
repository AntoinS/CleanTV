package com.cleanframe.philips;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.json.JSONObject;
import android.util.Base64;
import java.nio.charset.StandardCharsets;

/** A dedicated local ADB identity, encrypted by Android Keystore; never exported to JS or backups. */
final class HdmiAdbKey {
    private static final String ALIAS = "cleantv.hdmi.adb";
    record Identity(PrivateKey key, Certificate certificate) {}
    static Identity load(Context context) throws Exception {
        AtomicFile file = new AtomicFile(new File(context.getNoBackupFilesDir(), "hdmi-adb-key.bin"));
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if (!store.containsAlias(ALIAS)) {
            // Never silently replace an existing, but unreadable, authorized identity.
            if (file.getBaseFile().exists()) throw new IllegalStateException("key-unavailable");
            KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
            generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
            generator.generateKey();
        }
        SecretKey wrapping = (SecretKey) store.getKey(ALIAS, null);
        JSONObject data;
        if (file.getBaseFile().exists()) {
            byte[] blob = file.readFully();
            if (blob.length < 29 || blob.length > 16384) throw new IllegalStateException("key-unavailable");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, wrapping, new GCMParameterSpec(128, blob, 0, 12));
            data = new JSONObject(new String(cipher.doFinal(blob, 12, blob.length - 12), StandardCharsets.UTF_8));
        } else {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA"); generator.initialize(2048);
            java.security.KeyPair pair = generator.generateKeyPair();
            X500Name name = new X500Name("CN=CleanTV HDMI");
            long now = System.currentTimeMillis();
            byte[] cert = new JcaX509v3CertificateBuilder(name, new BigInteger(128, new SecureRandom()).add(BigInteger.ONE),
                    new Date(now - 86400000L), new Date(now + 315360000000L), name, pair.getPublic())
                    .build(new JcaContentSignerBuilder("SHA256withRSA").build(pair.getPrivate())).getEncoded();
            data = new JSONObject().put("private", Base64.encodeToString(pair.getPrivate().getEncoded(), Base64.NO_WRAP))
                    .put("certificate", Base64.encodeToString(cert, Base64.NO_WRAP));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, wrapping);
            FileOutputStream out = null;
            try { out = file.startWrite(); out.write(cipher.getIV()); out.write(cipher.doFinal(data.toString().getBytes(StandardCharsets.UTF_8))); file.finishWrite(out); }
            catch (Exception failure) { if (out != null) file.failWrite(out); throw failure; }
        }
        return new Identity(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.decode(data.getString("private"), Base64.NO_WRAP))),
                CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(Base64.decode(data.getString("certificate"), Base64.NO_WRAP))));
    }
}
