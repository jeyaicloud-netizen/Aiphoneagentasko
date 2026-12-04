package com.aiagent.autonomous;

import android.content.Context;
import android.os.Build;

import androidx.annotation.NonNull;

import org.bouncycastle.asn1.x500.X500Name;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajca.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajca.JcaX509v3CertificateBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajca.JcaContentSignerBuilder;
import org.conscrypt.Conscrypt;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.math.BigInteger;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;

import io.github.muntashirakon.adb.AbsAdbConnectionManager;

/**
 * Concrete libadb-android connection manager with Conscrypt TLSv1.3 and persisted
 * BouncyCastle RSA-2048 + X.509 credentials (no hidden sun.security APIs).
 */
public final class LocalAdbConnectionManager extends AbsAdbConnectionManager {

    private static volatile LocalAdbConnectionManager instance;

    private final PrivateKey privateKey;
    private final Certificate certificate;

    static {
        try {
            Security.insertProviderAt(Conscrypt.newProvider(), 1);
        } catch (Throwable ignored) {
        }
    }

    public static synchronized LocalAdbConnectionManager getInstance(Context context) throws Exception {
        if (instance == null) {
            instance = new LocalAdbConnectionManager(context.getApplicationContext());
        }
        return instance;
    }

    private LocalAdbConnectionManager(Context appContext) throws Exception {
        setApi(Build.VERSION.SDK_INT);

        File keyFile = new File(appContext.getFilesDir(), "adb_bridge_key.pk8");
        File certFile = new File(appContext.getFilesDir(), "adb_bridge_cert.der");

        if (keyFile.exists() && certFile.exists()) {
            byte[] keyBytes = readAllBytes(keyFile);
            byte[] certBytes = readAllBytes(certFile);
            KeyFactory kf = KeyFactory.getInstance("RSA");
            this.privateKey = kf.generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
            CertificateFactory cf = CertificateFactory.getInstance("X.509");
            this.certificate = cf.generateCertificate(new ByteArrayInputStream(certBytes));
        } else {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048, new SecureRandom());
            KeyPair kp = kpg.generateKeyPair();

            X500Name owner = new X500Name("CN=AutonomousPhoneAgent");
            BigInteger serial = BigInteger.valueOf(System.currentTimeMillis());
            Date notBefore = new Date(System.currentTimeMillis() - 86_400_000L);
            Date notAfter = new Date(System.currentTimeMillis() + 3650L * 86_400_000L);

            JcaX509v3CertificateBuilder certBuilder = new JcaX509v3CertificateBuilder(
                    owner, serial, notBefore, notAfter, owner, kp.getPublic()
            );
            ContentSigner signer = new JcaContentSignerBuilder("SHA256withRSA").build(kp.getPrivate());
            X509CertificateHolder holder = certBuilder.build(signer);
            Certificate generatedCert = new JcaX509CertificateConverter().getCertificate(holder);

            this.privateKey = kp.getPrivate();
            this.certificate = generatedCert;

            writeAllBytes(keyFile, this.privateKey.getEncoded());
            writeAllBytes(certFile, this.certificate.getEncoded());
        }
    }

    private static byte[] readAllBytes(File file) throws Exception {
        byte[] data = new byte[(int) file.length()];
        try (FileInputStream fis = new FileInputStream(file)) {
            int offset = 0;
            while (offset < data.length) {
                int read = fis.read(data, offset, data.length - offset);
                if (read < 0) break;
                offset += read;
            }
        }
        return data;
    }

    private static void writeAllBytes(File file, byte[] bytes) throws Exception {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            fos.write(bytes);
        }
    }

    @NonNull
    @Override
    protected PrivateKey getPrivateKey() {
        return privateKey;
    }

    @NonNull
    @Override
    protected Certificate getCertificate() {
        return certificate;
    }

    @NonNull
    @Override
    protected String getDeviceName() {
        return "AutonomousPhoneAgent";
    }
}
