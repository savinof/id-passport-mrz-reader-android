package it.links.scanmrz;

import android.content.Intent;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.IsoDep;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.DialogFragment;

import net.sf.scuba.smartcards.CardService;

import org.jmrtd.BACKeySpec;
import org.jmrtd.PassportService;
import org.jmrtd.lds.DG11File;
import org.jmrtd.lds.DG12File;
import org.jmrtd.lds.DG1File;
import org.jmrtd.lds.LDSFileUtil;
import org.jmrtd.lds.SODFile;
import org.spongycastle.jce.provider.BouncyCastleProvider;

import java.io.InputStream;
import java.security.Security;
import java.security.cert.CertPath;
import java.security.cert.CertPathValidator;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXCertPathValidatorResult;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import javax.security.auth.x500.X500Principal;



public class nfcReader extends AppCompatActivity implements NfcAdapter.ReaderCallback {

    private NfcAdapter nfcAdapter;
    public DG1File dg1;
    public DG11File dg11;
    public DG12File dg12;
    private TextView textview;
    private Map<Integer, byte[]> dgMap;
    private Mrz mrz;
    private boolean passport;
    public SODFile sod;
    Map<Integer, byte []> ceneri;
    private VerificaCertificati verificaCertificati;

    private static final String TAG = "e.nfcReader";
    public ProgressBar bar;
    public TextView textInfo;
    public Button btnCertificati;

    public ImageUtil imgUtil;
    static {
        Security.addProvider(new BouncyCastleProvider());
    }


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_nfc_reader);
        Intent scan = getIntent();
        passport = scan.getBooleanExtra("passport", false);
        try {
            mrz = new Mrz(scan.getStringExtra("number"), scan.getStringExtra("birth"), scan.getStringExtra("expiry"));
            mrz.setDataNascitaString(scan.getStringExtra("birth"));
            mrz.setDataScadenzaString(scan.getStringExtra("expiry"));
        } catch (Exception invalidScan) {
            finish();
            return;
        }


        textview = (TextView) findViewById(R.id.textView);
        textInfo = (TextView) findViewById(R.id.textInfo);
        btnCertificati = (Button) findViewById(R.id.button);
        /*textview.setText("Id carta: " + mrz.getIdCarta() + '\n' +
                "Data di nascita: " + mrz.getDataNascita() + '\n' +
                "Data di scadenza: " + mrz.getDataScadenza() + '\n');*/
        bar = (ProgressBar) findViewById(R.id.progressBar);
        bar.setVisibility(View.VISIBLE);
        runOnUiThread(() -> textInfo.setText("WAITING NFC TAG"));
        //bar.setProgress(5);

    }

    @Override
    public void onResume() {
        //sull'onResume dell'activity viene instanziato l'oggetto adapter e viene registrato l'evento
        super.onResume();
        nfcAdapter = NfcAdapter.getDefaultAdapter(this);
        if (isFinishing() || dg1 != null) return;
        if (nfcAdapter == null || !nfcAdapter.isEnabled()) {
            textInfo.setText("Attiva NFC e riapri la schermata.");
            return;
        }
        nfcAdapter.enableReaderMode(this, this, NfcAdapter.FLAG_READER_NFC_A | NfcAdapter.FLAG_READER_NFC_B |  NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK, null);
        imgUtil = new ImageUtil();
    }

    @Override
    public void onPause() {
        if (nfcAdapter != null) nfcAdapter.disableReaderMode(this);
        super.onPause();
    }

    public void onClickBtn(View v) {
        if (verificaCertificati != null) {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle("Certificato di riferimento")
                    .setMessage(verificaCertificati.toString())
                    .setPositiveButton(android.R.string.ok, null).show();
        }
    }

    @Override
    public synchronized void onTagDiscovered(Tag tag) {
        IsoDep isoDep = IsoDep.get(tag);
        if (isoDep == null || mrz == null) return;
        PassportService ps = null;
        try {
            dg1 = null;
            dg11 = null;
            dg12 = null;
            imgUtil = new ImageUtil();
            CardService cs = CardService.getInstance(isoDep);

            ps = new PassportService(cs);
            ps.open();
            ps.sendSelectApplet(false);

            BACKeySpec bacKey = new BACKeySpec() {
                @Override
                public String getDocumentNumber() {
                    return mrz.getIdCarta();
                }

                @Override
                public String getDateOfBirth() {
                    return mrz.getDataNascitaString();
                }

                @Override
                public String getDateOfExpiry() {
                    return mrz.getDataScadenzaString();
                }
            };
            bar.setProgress(5);
            runOnUiThread(() -> textInfo.setText("INIT BAC"));
            ps.doBAC(bacKey);
            bar.setProgress(15);
            runOnUiThread(() -> textInfo.setText("BAC OK"));
            readDg(ps);

            if (dg1 == null) throw new java.io.IOException("Missing DG1");
            boolean verified = false;
            try {
                validate();
                verified = verificaCertificati.getEsitoFinale() == 1;
            } catch (Exception unsupported) {
                verificaCertificati = null;
            }
            final boolean result = verified;
            popData();
            runOnUiThread(() -> {
                nfcAdapter.disableReaderMode(this);
                bar.setVisibility(View.INVISIBLE);
                textInfo.setText(result ? "Controlli locali completati" : "Dati letti · autenticità non verificata");
                if (verificaCertificati != null) btnCertificati.setVisibility(View.VISIBLE);
            });
        } catch (Exception failedRead) {
            dg1 = null;
            runOnUiThread(() -> textInfo.setText("Lettura non riuscita. Riprova."));
        } finally {
            if (ps != null) ps.close();
        }
    }

    public void readDg(PassportService ps) throws Exception {
        InputStream streamDati = null;
        InputStream streamHash = null;

        dgMap = new HashMap();

        try {
            streamDati = ps.getInputStream(PassportService.EF_SOD);
            sod = (SODFile) LDSFileUtil.getLDSFile(PassportService.EF_SOD, streamDati);
            ceneri = sod.getDataGroupHashes();
            bar.setProgress(20);
            runOnUiThread(() -> textInfo.setText("READ DATA GROUPS"));
            for (Integer i : ceneri.keySet()) {
                switch (i) {
                    case 1:
                        runOnUiThread(() -> textInfo.setText("READ MRZ"));
                        streamHash = ps.getInputStream(PassportService.EF_DG1);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        streamDati = ps.getInputStream(PassportService.EF_DG1);
                        dg1 = (DG1File) LDSFileUtil.getLDSFile(PassportService.EF_DG1, streamDati);
                        bar.setProgress(25);
                        break;
                    case 2:
                        runOnUiThread(() -> textInfo.setText("READ PIC"));
                        streamHash = ps.getInputStream(PassportService.EF_DG2);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        streamDati = ps.getInputStream(PassportService.EF_DG2);
                        imgUtil.parse(AppUtil.readBytes(streamDati), mrz);
                        bar.setProgress(30);
                        break;
                    case 3:
                        // Non è possibile leggere Dg3
                        bar.setProgress(35);
                        break;
                    case 4:
                        streamHash = ps.getInputStream(PassportService.EF_DG4);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(40);
                        break;
                    case 5:
                        streamHash = ps.getInputStream(PassportService.EF_DG5);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(45);
                        break;
                    case 6:
                        streamHash = ps.getInputStream(PassportService.EF_DG6);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(50);
                        break;
                    case 7:
                        streamHash = ps.getInputStream(PassportService.EF_DG7);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(55);
                        break;
                    case 8:
                        streamHash = ps.getInputStream(PassportService.EF_DG8);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(60);
                        break;
                    case 9:
                        streamHash = ps.getInputStream(PassportService.EF_DG9);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(65);
                        break;
                    case 10:
                        streamHash = ps.getInputStream(PassportService.EF_DG10);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(70);
                        break;
                    case 11:
                        runOnUiThread(() -> textInfo.setText("READ DETAILS"));
                        streamHash = ps.getInputStream(PassportService.EF_DG11);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        streamDati = ps.getInputStream(PassportService.EF_DG11);
                        dg11 = (DG11File) LDSFileUtil.getLDSFile(PassportService.EF_DG11, streamDati);
                        bar.setProgress(75);
                        break;
                    case 12:
                        streamHash = ps.getInputStream(PassportService.EF_DG12);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        streamDati = ps.getInputStream(PassportService.EF_DG12);
                        dg12 = (DG12File) LDSFileUtil.getLDSFile(PassportService.EF_DG12, streamDati);
                        bar.setProgress(80);
                        break;
                    case 13:
                        streamHash = ps.getInputStream(PassportService.EF_DG13);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(85);
                        break;
                    case 14:
                        streamHash = ps.getInputStream(PassportService.EF_DG14);
                        dgMap.put(i, AppUtil.getSha1(AppUtil.readBytes(streamHash)));
                        bar.setProgress(90);
                        break;
                }
            }

        } finally {
            if (streamDati != null) streamDati.close();
            if (streamHash != null) streamHash.close();
        }
    }

    public void validate() throws Exception {
        verificaCertificati = new VerificaCertificati();
        runOnUiThread(() -> textInfo.setText("VALIDATION"));

        // verifico doc signature certificate
        X509Certificate dsc = sod.getDocSigningCertificate();
        dsc.checkValidity();
        if (!sod.checkDocSignature(dsc)) return;

        // recupero country signing certification authority
        InputStream ims = getAssets().open("CSCA03.cer");
        X509Certificate csca = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(ims);
        csca.checkValidity();
        bar.setProgress(95);
        // verifico catena certificati
        PKIXCertPathValidatorResult pKIXCertPathValidatorResult = null;
        CertPathValidator instance2 = CertPathValidator.getInstance("PKIX");
        CertPath generateCertPath = CertificateFactory.getInstance("X509").generateCertPath(Arrays.asList(new X509Certificate[]{dsc, csca}));
        TrustAnchor trustAnchor = new TrustAnchor(csca, null);
        HashSet hashSet = new HashSet();
        hashSet.add(trustAnchor);
        PKIXParameters pKIXParameters = new PKIXParameters(hashSet);
        pKIXParameters.setRevocationEnabled(false);
        pKIXCertPathValidatorResult = (PKIXCertPathValidatorResult) instance2.validate(generateCertPath, pKIXParameters);
        X509Certificate trustedCert = pKIXCertPathValidatorResult.getTrustAnchor().getTrustedCert();
        trustedCert.checkValidity();
        verificaCertificati.setEsitoFinale(1);

        // verifico hash dg
        for (Integer i : dgMap.keySet()) {
            if(AppUtil.areEqual(dgMap.get(i),ceneri.get(i))){
                Log.i(TAG,"DG " + i + " HASH OK");
            } else {
                Log.i(TAG,"ERROR: DG " + i + " HASH FAIL");
                verificaCertificati.setEsitoFinale(0);
            }
        }

        // pop verifica certificati

        verificaCertificati.setAlgoritmo(trustedCert.getSigAlgName());
        verificaCertificati.setOid(trustedCert.getSigAlgOID());
        verificaCertificati.setTipoCertificato(trustedCert.getType());
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("dd/MM/yyyy");
        verificaCertificati.setDataScadenza(simpleDateFormat.format(trustedCert.getNotAfter()));
        verificaCertificati.setDataEmissione(simpleDateFormat.format(trustedCert.getNotBefore()));
        verificaCertificati.setSerialNumber(trustedCert.getSerialNumber().toString());
        verificaCertificati.setNumeroVersione(String.valueOf(trustedCert.getVersion()));
        X500Principal issuerX500Principal = trustedCert.getIssuerX500Principal();
        X500Principal subjectX500Principal = trustedCert.getSubjectX500Principal();
        verificaCertificati.setIssure(issuerX500Principal.getName());
        verificaCertificati.setSubject(subjectX500Principal.getName());

        //impostare esito finale
        if (verificaCertificati.getEsitoFinale() == 0) {
            Log.i(TAG,"Esito verifica certificati negativo");
        }
        bar.setProgress(100);

    }
    public void popData() {
        mrz.setCognome(dg1.getMRZInfo().getPrimaryIdentifier());
        mrz.setNome(dg1.getMRZInfo().getSecondaryIdentifier());
        mrz.setSesso(dg1.getMRZInfo().getGender().toString());
        mrz.setCittadinanza(dg1.getMRZInfo().getNationality());
        mrz.setDocType(Integer.toString(dg1.getMRZInfo().getDocumentType()));

        try {
            mrz.setMrz(dg1.getMRZInfo().toString().replaceAll("\\s", ""));
        } catch (Exception e) {
            throw new IllegalStateException("Invalid DG1");
        }

        mrz.setDataNascita(mrz.getDataNascita());

        runOnUiThread(new Runnable() {

            @Override
            public void run() {

                ImageView imageView = findViewById(R.id.imageView);
                imageView.setImageBitmap(mrz.getFoto());
                textview.setText("Id carta: " + mrz.getIdCarta() + '\n' +
                "Data di nascita: " + mrz.getDataNascita() + '\n' +
                "Data di scadenza: " + mrz.getDataScadenza() + '\n');
                textview.append(
                        "Nome: " + mrz.getNome() + "\n" +
                                "Cognome: " + mrz.getCognome() + "\n" +
                                "Sesso: " + mrz.getSesso() + "\n" +
                                "Nazionalità: " + mrz.getCountry() + "\n" +
                                "DocType: " + mrz.getDocType() + "\n"
                );
                if (!passport && dg11 != null && dg12 != null) {
                    mrz.setCf(dg11.getPersonalNumber());
                    if (dg11.getPlaceOfBirth() != null) mrz.setLuogoDiNascita(dg11.getPlaceOfBirth());
                    if (dg11.getPermanentAddress() != null) mrz.setResidenza(dg11.getPermanentAddress());
                    mrz.setAuthority(dg12.getIssuingAuthority());
                    mrz.setEmissione(String.valueOf(dg12.getDateOfIssue()));
                    textview.append(
                            "Cod Fiscale: " + mrz.getCf() + "\n" +
                                    "Luogo di nascita: " + mrz.getLuogoDiNascita() + "\n" +
                                    "Residenza: " + mrz.getResidenza() + "\n" +
                                    "Issuing Authority: " + dg12.getIssuingAuthority() + "\n" +
                                    "Date of issue: " + dg12.getDateOfIssue() + "\n"
                    );

                }

            }
        });


    }


}
