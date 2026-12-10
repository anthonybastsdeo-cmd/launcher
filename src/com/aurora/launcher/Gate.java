package com.aurora.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.method.DigitsKeyListener;
import android.util.Base64;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class Gate {
    private static final int OFF = 0;
    private static final int PIN = 1;
    private static final int PATTERN = 2;
    private static final int DEVICE = 3;
    private static final int REQUEST_FIRST = 0x5200;
    private static final int REQUEST_LAST = 0x52ff;
    private static final int ACCENT = AuraPalette.ACCENT;
    private static final int ATTEMPTS_BEFORE_COOLDOWN = 5;
    private static final long MAX_COOLDOWN_MILLIS = 300_000;
    private static final ExecutorService CRYPTO = Executors.newSingleThreadExecutor();

    private final MainActivity activity;
    private final SharedPreferences stored;
    private AlertDialog dialog;
    private CancellationSignal biometric;
    private Runnable deviceResult;
    private int requestCode = REQUEST_LAST;
    private int pendingRequest;
    private int generation;
    private int draftGrid=3;
    private boolean working;
    private Runnable cleanup;

    Gate(MainActivity activity) {
        this.activity = activity;
        stored = activity.getSharedPreferences("aurora_gate", Activity.MODE_PRIVATE);
    }

    String unlockLabel() {
        switch(mode()){
            case PIN:return "Usar PIN";
            case PATTERN:return "Desenhar padrão";
            case DEVICE:return "Autenticar";
            default:return "Deslizar";
        }
    }

    boolean enabled() {
        return mode() != OFF;
    }

    void unlock(Runnable success) {
        if (!enabled()) {
            success.run();
            return;
        }
        if (available()) authenticate(success);
    }

    void settings() {
        if (!available()) return;
        if (enabled()) authenticate(this::chooseMode);
        else chooseMode();
    }

    void cancel() {
        generation++;
        working = false;
        closeDialog();
        if (biometric != null) {
            CancellationSignal signal = biometric;
            biometric = null;
            signal.cancel();
        }
        if (pendingRequest != 0) {
            int request = pendingRequest;
            pendingRequest = 0;
            deviceResult = null;
            activity.finishActivity(request);
        }
    }

    boolean result(int request, int result) {
        if (request < REQUEST_FIRST || request > REQUEST_LAST) return false;
        if (request == pendingRequest) {
            Runnable success = deviceResult;
            pendingRequest = 0;
            deviceResult = null;
            if (result == Activity.RESULT_OK && success != null && isActive()) success.run();
        }
        return true;
    }

    private int mode() {
        return stored.getInt("mode", OFF);
    }

    private boolean isActive() {
        return !activity.isFinishing() && !activity.isDestroyed();
    }

    private boolean available() {
        return isActive() && dialog == null && biometric == null
                && pendingRequest == 0 && !working;
    }

    private void authenticate(Runnable success) {
        if (mode() == DEVICE) {
            devicePrompt("Desbloquear o Aurora", true, success);
        } else {
            verifyLocal(mode(), success);
        }
    }

    private void verifyLocal(int mode, Runnable success) {
        boolean pattern = mode == PATTERN;
        LinearLayout body = form();
        TextView message = line(pattern ? "Passe pelos pontos do seu padrão." : "Digite o PIN do AURA OS.");
        message.setGravity(Gravity.CENTER);message.setTextSize(18);
        AuraTypography.apply(message,18,true);
        body.addView(message);
        PatternPad pad = pattern ? addPattern(body,stored.getInt("patternGrid",3)) : null;
        EditText pin = pattern ? null : addPin(body, "PIN do AURA OS");
        if (!pattern) {
            pin.setGravity(Gravity.CENTER);pin.setLetterSpacing(.28f);pin.setTextSize(22);
            addKeypad(body,pin);
        }
        Runnable erase = pattern ? pad::clear : () -> pin.getText().clear();
        AlertDialog prompt = show(new AlertDialog.Builder(activity)
                .setTitle("Desbloquear AURA OS")
                .setView(scrolling(body))
                .setPositiveButton("Desbloquear", null)
                .setNeutralButton("Usar Android", null)
                .setNegativeButton("Cancelar", null), erase, pin);

        Runnable cooldown = new Runnable() {
            @Override public void run() {
                if (dialog != prompt) return;
                long remaining = remainingLock();
                if (remaining > 0) {
                    message.setText(String.format(new Locale("pt", "BR"),
                            "Tente novamente em %d s ou use a credencial do Android.",
                            (remaining + 999) / 1000));
                    prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    message.postDelayed(this, Math.min(1000, remaining));
                } else if (!working) {
                    if (!prompt.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled()) {
                        message.setText(pattern ? "Passe pelos pontos do seu padrão." : "Digite o PIN do AURA OS.");
                    }
                    prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                }
            }
        };

        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (working || remainingLock() > 0) return;
            char[] secret = pattern ? pad.value() : read(pin);
            if (secret.length == 0) {
                message.setText(pattern ? "Desenhe o padrão." : "Digite seu PIN.");
                return;
            }
            byte[] salt = bytes("salt");
            byte[] expected = bytes("hash");
            if (salt.length != 24 || expected.length != 32) {
                clear(secret);
                erase.run();
                message.setText("Use a credencial do Android para recuperar o acesso.");
                return;
            }
            erase.run();
            working = true;
            int activeGeneration = generation;
            message.setText("Verificando…");
            prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            CRYPTO.execute(() -> {
                byte[] actual = hash(secret, salt, stored.getBoolean("keyed",false));
                boolean matches = actual != null && MessageDigest.isEqual(expected, actual);
                if (actual != null) Arrays.fill(actual, (byte) 0);
                Arrays.fill(expected, (byte) 0);
                activity.runOnUiThread(() -> {
                    if (generation != activeGeneration || dialog != prompt || !isActive()) return;
                    working = false;
                    if (matches) {
                        clearFailures();
                        closeDialog();
                        success.run();
                    } else {
                        if (actual != null) failAttempt();
                        int left = stored.getInt("attemptLimit", ATTEMPTS_BEFORE_COOLDOWN) - stored.getInt("failed", 0);
                        String wrong = pattern ? "Padrão incorreto." : "PIN incorreto.";
                        message.setText(actual == null ? "Não foi possível verificar. Use a credencial do Android."
                                : left > 0 ? wrong + " " + left + (left == 1 ? " tentativa restante antes da pausa."
                                        : " tentativas restantes antes da pausa.") : wrong);
                        if (actual != null) shake(message);
                        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(remainingLock() == 0);
                        if (remainingLock() > 0) cooldown.run();
                    }
                });
            });
        });
        prompt.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
            if (!deviceSecure()) {
                message.setText("Nenhuma credencial está configurada no Android.");
                return;
            }
            cancel();
            devicePrompt("Recuperar acesso ao Aurora", false, () -> {
                clearFailures();
                success.run();
            });
        });
        cooldown.run();
    }

    private void chooseMode() {
        if (!isActive()) return;
        String[] options = {"Somente deslize", "PIN do AURA OS", "Padrão do AURA OS", "Credencial do Android"};
        show(new AlertDialog.Builder(activity)
                .setTitle("Proteção do AURA OS")
                .setNeutralButton("Tentativas",(d,i)->activity.getWindow().getDecorView().post(()->
                    show(new AlertDialog.Builder(activity).setTitle("Tentativas antes da pausa")
                        .setItems(new String[]{"3 tentativas","5 tentativas","8 tentativas"},(w,n)->
                            stored.edit().putInt("attemptLimit",new int[]{3,5,8}[n]).apply()),null,null)))
                .setSingleChoiceItems(options, mode(), (window, option) -> {
                    closeDialog();
                    if (option == PIN) {
                        setupPin();
                    } else if (option == PATTERN) {
                        show(new AlertDialog.Builder(activity).setTitle("Grade do padrão")
                                .setItems(new String[]{"3 × 3","4 × 4"},(d,i)->{
                                    closeDialog();draftGrid=3+i;setupPattern(null);
                                }).setNegativeButton("Cancelar",null),null,null);
                    } else if (option == DEVICE) {
                        devicePrompt("Ativar credencial do Android", false,
                                () -> save(DEVICE, null, null));
                    } else {
                        save(OFF, null, null);
                    }
                })
                .setNegativeButton("Cancelar", null), null, null);
    }

    private void setupPin() {
        LinearLayout body = form();
        TextView help = line("Crie um PIN de 1 a 12 dígitos e confirme.");
        body.addView(help);
        EditText pin = addPin(body, "Novo PIN");
        EditText confirmation = addPin(body, "Confirme o PIN");
        Runnable wipe = () -> {
            pin.getText().clear();
            confirmation.getText().clear();
        };
        AlertDialog prompt = show(new AlertDialog.Builder(activity)
                .setTitle("PIN do AURA OS")
                .setView(scrolling(body))
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", null), wipe, pin);
        pin.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence text, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence text, int start, int before, int count) {
                help.setText(text.length() > 0 && text.length() < 4
                        ? "Um PIN curto é mais fácil de adivinhar. Se puder, use pelo menos 4 dígitos."
                        : "Crie um PIN de 1 a 12 dígitos e confirme.");
            }
            @Override public void afterTextChanged(Editable text) {}
        });
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (working) return;
            char[] entered = read(pin);
            char[] repeated = read(confirmation);
            boolean same = Arrays.equals(entered, repeated);
            clear(repeated);
            if (entered.length == 0 || !same) {
                clear(entered);
                help.setText("Digite o mesmo PIN nos dois campos.");
                return;
            }
            wipe.run();
            processSetup(PIN, entered, prompt, help);
        });
    }

    private void setupPattern(char[] first) {
        LinearLayout body = form();
        TextView help = line(first == null ? "Ligue pelo menos quatro pontos." : "Repita o padrão para confirmar.");
        body.addView(help);
        PatternPad pattern = addPattern(body,draftGrid);
        AlertDialog prompt = show(new AlertDialog.Builder(activity)
                .setTitle("Padrão do AURA OS")
                .setView(scrolling(body))
                .setPositiveButton(first == null ? "Continuar" : "Salvar", null)
                .setNegativeButton("Cancelar", null), () -> {
                    pattern.clear();
                    clear(first);
                }, null);

        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            if (working) return;
            char[] entered = pattern.value();
            if (entered.length < 4) {
                clear(entered);
                help.setText("Ligue pelo menos quatro pontos.");
                return;
            }
            if (first == null) {
                closeDialog();
                setupPattern(entered);
            } else if (!Arrays.equals(first, entered)) {
                clear(entered);
                pattern.clear();
                help.setText("Os padrões são diferentes. Repita o primeiro.");
            } else {
                pattern.clear();
                processSetup(PATTERN, entered, prompt, help);
            }
        });
    }

    private void processSetup(int mode, char[] secret, AlertDialog prompt, TextView message) {
        working = true;
        int activeGeneration = generation;
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        message.setText("Salvando…");
        CRYPTO.execute(() -> {
            byte[] salt = new byte[24];
            new SecureRandom().nextBytes(salt);
            byte[] hashed = hash(secret, salt, true);
            activity.runOnUiThread(() -> {
                try {
                    if (generation != activeGeneration || dialog != prompt || !isActive()) return;
                    working = false;
                    if (hashed == null) {
                        message.setText("Não foi possível salvar. Tente novamente.");
                        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        return;
                    }
                    save(mode, salt, hashed);
                    closeDialog();
                } finally {
                    if (hashed != null) Arrays.fill(hashed, (byte) 0);
                }
            });
        });
    }

    private void save(int mode, byte[] salt, byte[] hash) {
        SharedPreferences.Editor edit = stored.edit().putInt("mode", mode).putBoolean("keyed",hash!=null)
                .remove("failed").remove("retryAt").remove("startedAt").remove("boot");
        if (salt == null || hash == null) {
            edit.remove("salt").remove("hash");
        } else {
            edit.putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP));
            edit.putString("hash", Base64.encodeToString(hash, Base64.NO_WRAP));
        }
        if(mode==PATTERN)edit.putInt("patternGrid",draftGrid);
        edit.apply();
        activity.onProtectionChanged();
        toast(mode == OFF ? "Proteção do AURA OS desativada." : "Proteção do AURA OS salva.");
    }

    private void devicePrompt(String title, boolean allowBiometric, Runnable success) {
        if (!available()) return;
        if (!deviceSecure()) {
            toast("Configure um PIN, padrão ou senha nas configurações do Android.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            nativePrompt(title, allowBiometric, success);
        } else {
            credentialActivity(title, success);
        }
    }

    private boolean deviceSecure() {
        KeyguardManager manager = activity.getSystemService(KeyguardManager.class);
        return manager != null && manager.isDeviceSecure();
    }

    private void nativePrompt(String title, boolean allowBiometric, Runnable success) {
        int allowed = BiometricManager.Authenticators.DEVICE_CREDENTIAL;
        if (allowBiometric) allowed |= BiometricManager.Authenticators.BIOMETRIC_STRONG;
        CancellationSignal signal = new CancellationSignal();
        int activeGeneration = generation;
        biometric = signal;
        try {
            new BiometricPrompt.Builder(activity)
                    .setTitle(title)
                    .setAllowedAuthenticators(allowed)
                    .build()
                    .authenticate(signal, activity.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                        @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                            if (biometric != signal || generation != activeGeneration) return;
                            biometric = null;
                            if (isActive()) success.run();
                        }

                        @Override public void onAuthenticationError(int error, CharSequence reason) {
                            if (biometric != signal || generation != activeGeneration) return;
                            biometric = null;
                            if (!isActive()) return;
                            if (error == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE
                                    || error == BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT
                                    || error == BiometricPrompt.BIOMETRIC_ERROR_UNABLE_TO_PROCESS) {
                                credentialActivity(title, success);
                            }
                        }
                    });
        } catch (RuntimeException unavailable) {
            biometric = null;
            credentialActivity(title, success);
        }
    }

    @SuppressWarnings("deprecation")
    private void credentialActivity(String title, Runnable success) {
        KeyguardManager manager = activity.getSystemService(KeyguardManager.class);
        Intent confirm = manager == null ? null
                : manager.createConfirmDeviceCredentialIntent(title, "Use sua credencial do Android.");
        if (confirm == null) {
            toast("A credencial do Android está indisponível.");
            return;
        }
        requestCode = requestCode == REQUEST_LAST ? REQUEST_FIRST : requestCode + 1;
        pendingRequest = requestCode;
        deviceResult = success;
        try {
            activity.startActivityForResult(confirm, requestCode);
        } catch (RuntimeException unavailable) {
            pendingRequest = 0;
            deviceResult = null;
            toast("A credencial do Android está indisponível.");
        }
    }

    private void shake(android.view.View view) {
        view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        float distance = dp(8);
        view.animate().translationX(distance).setDuration(45).withEndAction(() ->
                view.animate().translationX(-distance).setDuration(60).withEndAction(() ->
                        view.animate().translationX(0).setDuration(45)));
    }

    private void failAttempt() {
        int failed = Math.min(50, stored.getInt("failed", 0) + 1);
        SharedPreferences.Editor edit = stored.edit().putInt("failed", failed);
        int limit=stored.getInt("attemptLimit",ATTEMPTS_BEFORE_COOLDOWN);
        if (failed >= limit) {
            long now = SystemClock.elapsedRealtime();
            int escalation = Math.min(4, failed - limit);
            long delay = Math.min(MAX_COOLDOWN_MILLIS, 30_000L << escalation);
            edit.putLong("startedAt", now).putLong("retryAt", now + delay).putInt("boot", bootCount());
        }
        edit.apply();
    }

    private long remainingLock() {
        long until = stored.getLong("retryAt", 0);
        if (until == 0) return 0;
        long now = SystemClock.elapsedRealtime();
        long started = stored.getLong("startedAt", now);
        int boot = bootCount();
        int previousBoot = stored.getInt("boot", -1);
        if ((boot >= 0 && previousBoot >= 0 && boot != previousBoot) || now < started) {
            until = now + Math.min(MAX_COOLDOWN_MILLIS, Math.max(0, until - started));
            stored.edit().putLong("startedAt", now).putLong("retryAt", until).putInt("boot", boot).apply();
        }
        long remaining = Math.max(0, until - now);
        if (remaining == 0) stored.edit().remove("retryAt").remove("startedAt").remove("boot").apply();
        return remaining;
    }

    private int bootCount() {
        try {
            return Settings.Global.getInt(activity.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
        } catch (SecurityException unavailable) {
            return -1;
        }
    }

    private void clearFailures() {
        stored.edit().remove("failed").remove("retryAt").remove("startedAt").remove("boot").apply();
    }

    private byte[] bytes(String key) {
        try {
            return Base64.decode(stored.getString(key, ""), Base64.DEFAULT);
        } catch (IllegalArgumentException invalid) {
            return new byte[0];
        }
    }

    private static byte[] hash(char[] secret, byte[] salt,boolean keyed) {
        PBEKeySpec spec = new PBEKeySpec(secret, salt, 310_000, 256);
        try {
            byte[] derived=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            if(!keyed)return derived;
            try {
                String alias="aura.local.gate.v1";
                java.security.KeyStore store=java.security.KeyStore.getInstance("AndroidKeyStore");
                store.load(null);
                if(!store.containsAlias(alias)){
                    javax.crypto.KeyGenerator generator=javax.crypto.KeyGenerator.getInstance("HmacSHA256","AndroidKeyStore");
                    generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(alias,
                            android.security.keystore.KeyProperties.PURPOSE_SIGN).setDigests("SHA-256").build());
                    generator.generateKey();
                }
                javax.crypto.Mac mac=javax.crypto.Mac.getInstance("HmacSHA256");
                mac.init(store.getKey(alias,null));return mac.doFinal(derived);
            } finally {Arrays.fill(derived,(byte)0);}
        } catch (GeneralSecurityException | java.io.IOException unavailable) {
            return null;
        } finally {
            spec.clearPassword();
            clear(secret);
        }
    }

    private static char[] read(EditText pin) {
        Editable text = pin.getText();
        char[] secret = new char[text.length()];
        text.getChars(0, text.length(), secret, 0);
        return secret;
    }

    private static void clear(char[] secret) {
        if (secret != null) Arrays.fill(secret, '\0');
    }

    private AlertDialog show(AlertDialog.Builder builder, Runnable erase, EditText focus) {
        AlertDialog prompt = builder.create();
        dialog = prompt;
        cleanup = erase;
        prompt.setCanceledOnTouchOutside(false);
        prompt.setOnDismissListener(window -> {
            if (dialog == prompt) {
                generation++;
                working = false;
                finishDialog();
            }
        });
        prompt.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if (focus != null) {
            focus.requestFocus();
            prompt.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
                    | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        prompt.show();
        android.view.Window window=prompt.getWindow();
        window.setGravity(Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        int material=GlassAppearance.mode(activity);
        int top=material==GlassAppearance.HUD?0xff382a21:0xf42b3c52;
        int bottom=material==GlassAppearance.HUD?0xff1c1613:0xfc141e2b;
        if(material==GlassAppearance.OPAQUE)top=0xff273447;
        android.graphics.drawable.GradientDrawable panel=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        panel.setCornerRadius(dp(32));panel.setStroke(dp(1),0x778ac8ec);
        window.setBackgroundDrawable(new android.graphics.drawable.InsetDrawable(panel,dp(7),dp(5),dp(7),dp(8)));
        window.setLayout(Math.min(activity.getResources().getDisplayMetrics().widthPixels,dp(474)),-2);
        window.setDimAmount(.58f);
        for(int id:new int[]{-1,-2,-3})prompt.getButton(id).setTextColor(AuraPalette.ACCENT);
        if(android.os.Build.VERSION.SDK_INT>=31 && material!=GlassAppearance.OPAQUE && !GlassAppearance.lowPower(activity))
            window.setBackgroundBlurRadius(dp(12));
        return prompt;
    }

    private void closeDialog() {
        AlertDialog active = dialog;
        finishDialog();
        if (active != null) active.dismiss();
    }

    private void finishDialog() {
        dialog = null;
        Runnable erase = cleanup;
        cleanup = null;
        if (erase != null) erase.run();
    }

    private LinearLayout form() {
        LinearLayout body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(22), dp(12), dp(22), dp(4));
        return body;
    }

    private ScrollView scrolling(View body) {
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(body);
        return scroll;
    }

    private TextView line(String label) {
        TextView view = new TextView(activity);
        view.setText(label);
        AuraTypography.apply(view,15,false);
        view.setTextColor(AuraPalette.INK);
        view.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        return view;
    }

    private EditText addPin(LinearLayout body, String label) {
        EditText field = new EditText(activity);
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        field.setKeyListener(DigitsKeyListener.getInstance("0123456789"));
        field.setFilters(new InputFilter[] {new InputFilter.LengthFilter(12)});
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setSaveEnabled(false);
        field.setSingleLine(true);
        field.setHint(label);
        field.setBackground(Glass.surface(activity,16,0xff32666f,74));
        field.setTextColor(0xffefffff);field.setHintTextColor(0xffc1d9dc);
        field.setPadding(dp(14),dp(9),dp(14),dp(9));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(8);
        body.addView(field, size);
        return field;
    }

    private android.graphics.drawable.Drawable iosKey() {
        android.graphics.drawable.GradientDrawable fill=new android.graphics.drawable.GradientDrawable();
        fill.setShape(android.graphics.drawable.GradientDrawable.OVAL);fill.setColors(new int[]{0x65c5dbef,0x302e455b});
        fill.setStroke(dp(1),0x55d8eafb);
        android.graphics.drawable.GradientDrawable mask=new android.graphics.drawable.GradientDrawable();
        mask.setShape(android.graphics.drawable.GradientDrawable.OVAL);mask.setColor(0xffffffff);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x66ffffff),fill,mask);
    }

    /** Pontos de PIN no estilo do iOS: vazio = contorno, digitado = preenchido. */
    private final class PinDots extends View {
        private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        private int count;
        private float pop=1;
        private android.animation.ValueAnimator activePulse;

        PinDots() {
            super(activity);
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void set(int length) {
            boolean grew=length>count;
            count=Math.max(0,Math.min(12,length));
            if(activePulse!=null){activePulse.cancel();activePulse=null;}
            if(grew && android.animation.ValueAnimator.areAnimatorsEnabled()&&!PanelMotion.reduced(activity)){
                activePulse=android.animation.ValueAnimator.ofFloat(0,1);
                activePulse.setDuration(210);activePulse.setInterpolator(new Spring(7f,8f));
                activePulse.addUpdateListener(a->{pop=(float)a.getAnimatedValue();invalidate();});
                activePulse.start();
            }else{pop=1;invalidate();}
        }
        @Override protected void onDetachedFromWindow(){
            if(activePulse!=null)activePulse.cancel();
            activePulse=null;super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            int slots=Math.max(4,count);
            float gap=Math.min(dp(22),Math.max(1,(getWidth()-dp(14))/(float)slots)),radius=Math.min(dp(7),gap*.31f);
            float start=getWidth()/2f-gap*(slots-1)/2f,y=getHeight()/2f;
            for(int i=0;i<slots;i++){
                float x=start+gap*i;
                if(i<count){
                    float size=i==count-1?radius*(.6f+.4f*pop):radius;
                    ink.setStyle(Paint.Style.FILL);ink.setColor(0xffffffff);
                    canvas.drawCircle(x,y,size,ink);
                } else {
                    ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp(1.5f));ink.setColor(0xb3ffffff);
                    canvas.drawCircle(x,y,radius,ink);
                }
            }
        }
    }

    private void addKeypad(LinearLayout body, EditText field) {
        field.setShowSoftInputOnFocus(false);
        field.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance());
        PinDots dots = new PinDots();
        LinearLayout.LayoutParams dotsSize = new LinearLayout.LayoutParams(-1, dp(40));
        dotsSize.topMargin = dp(6);dotsSize.bottomMargin = dp(10);
        body.addView(dots, Math.max(0, body.indexOfChild(field)), dotsSize);
        field.setVisibility(View.GONE);
        field.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t,int a,int b,int c) {}
            @Override public void onTextChanged(CharSequence t,int a,int b,int c) {}
            @Override public void afterTextChanged(android.text.Editable e) {dots.set(e.length());}
        });
        String[] letters={"","ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ","","",""};
        int side=Math.min(70,Math.max(48,(activity.getResources().getConfiguration().screenHeightDp-280)/5));
        String[] keys={"1","2","3","4","5","6","7","8","9","","0","⌫"};
        for(int r=0;r<4;r++) {
            LinearLayout strip=new LinearLayout(activity);
            strip.setGravity(Gravity.CENTER);body.addView(strip,new LinearLayout.LayoutParams(-1,-2));
            for(int c=0;c<3;c++) {
                String key=keys[3*r+c];
                TextView tile=line(key);
                tile.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
                tile.setContentDescription(key.equals("⌫")?"Apagar último dígito":key);
                tile.setGravity(Gravity.CENTER);tile.setTextSize(30);tile.setTypeface(android.graphics.Typeface.create("sans-serif-light",android.graphics.Typeface.NORMAL));
                String sub=letters[3*r+c];
                if(!sub.isEmpty()){
                    android.text.SpannableString text=new android.text.SpannableString(key+"\n"+sub);
                    text.setSpan(new android.text.style.RelativeSizeSpan(.4f),2,text.length(),0);tile.setText(text);
                }
                tile.setBackground(iosKey());
                if(key.isEmpty()){tile.setVisibility(View.INVISIBLE);tile.setClickable(false);}
                LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(side),dp(side));
                size.setMargins(dp(5),dp(3),dp(5),dp(3));
                strip.addView(tile,size);
                tile.setFilterTouchesWhenObscured(true);
                if(key.isEmpty())continue;
                tile.setOnClickListener(v->{
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
                    if(key.equals("⌫")) { if(field.length()>0)field.getText().delete(field.length()-1,field.length()); }
                    else field.append(key);
                    if(android.animation.ValueAnimator.areAnimatorsEnabled() && !activity.getSharedPreferences("aurora",0).getBoolean("reduceMotion",false)) {
                        v.setScaleX(.9f);v.setScaleY(.9f);v.animate().scaleX(1).scaleY(1).setDuration(245).setInterpolator(new Spring(7f,8f)).start();
                    }
                });
            }
        }
    }

    private PatternPad addPattern(LinearLayout body,int grid) {
        PatternPad pad = new PatternPad(grid);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(240), dp(240));
        size.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(pad, size);
        TextView reset = line("Limpar padrão");
        reset.setPadding(dp(4), dp(8), dp(4), dp(8));
        reset.setMinHeight(dp(44));
        reset.setGravity(Gravity.CENTER);
        reset.setTextColor(ACCENT);
        reset.setFocusable(true);
        reset.setOnClickListener(view -> pad.clear());
        body.addView(reset, new LinearLayout.LayoutParams(-1, -2));
        return pad;
    }

    private int dp(float value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
    }

    private final class PatternPad extends ViewGroup {
        private final int[] points = new int[16];
        private final int grid;
        private final boolean[] used = new boolean[16];
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final AccessibilityManager accessibility;
        private int length;
        private boolean dragging;
        private float x;
        private float y;

        PatternPad(int count) {
            super(activity);
            grid=count==4?4:3;
            setWillNotDraw(false);
            accessibility = activity.getSystemService(AccessibilityManager.class);
            for (int index = 0; index < grid*grid; index++) {
                View dot = new Dot();
                int point = index;
                dot.setContentDescription("Ponto " + (index + 1));
                dot.setFocusable(true);
                dot.setOnClickListener(view -> select(point));
                addView(dot);
            }
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int side = Math.min(resolveSize(dp(240), widthSpec), resolveSize(dp(240), heightSpec));
            setMeasuredDimension(side, side);
            int tile = View.MeasureSpec.makeMeasureSpec(side / grid, View.MeasureSpec.EXACTLY);
            for (int index = 0; index < grid*grid; index++) getChildAt(index).measure(tile, tile);
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int tile = getWidth() / grid;
            for (int index = 0; index < grid*grid; index++) {
                int x = index % grid * tile;
                int y = index / grid * tile;
                getChildAt(index).layout(x, y, x + tile, y + tile);
            }
        }

        @Override public boolean onInterceptTouchEvent(MotionEvent event) {
            return accessibility == null || !accessibility.isTouchExplorationEnabled();
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);
                    clear();
                    dragging = true;
                    touch(event.getX(), event.getY());
                    return true;
                case MotionEvent.ACTION_MOVE:
                    for (int index = 0; index < event.getHistorySize(); index++) {
                        touch(event.getHistoricalX(index), event.getHistoricalY(index));
                    }
                    touch(event.getX(), event.getY());
                    return true;
                case MotionEvent.ACTION_UP:
                    touch(event.getX(), event.getY());
                    dragging = false;
                    getParent().requestDisallowInterceptTouchEvent(false);
                    invalidate();
                    performClick();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    clear();
                    return true;
                default:
                    return true;
            }
        }

        @Override public boolean performClick() {
            super.performClick();
            return true;
        }

        private void touch(float x, float y) {
            this.x = x;
            this.y = y;
            float radius = getWidth() / grid * .306f;
            for (int point = 0; point < grid*grid; point++) {
                if (Math.hypot(x - x(point), y - y(point)) <= radius) select(point);
            }
            invalidate();
        }

        private void select(int point) {
            if (used[point]) return;
            if (length != 0) {
                int previous = points[length - 1];
                int dx=point%grid-previous%grid,dy=point/grid-previous/grid;
                int steps=Math.max(Math.abs(dx),Math.abs(dy));
                for(int i=1;i<steps;i++){
                    if(dx*i%steps!=0 || dy*i%steps!=0)continue;
                    int crossed=(previous/grid+dy*i/steps)*grid+previous%grid+dx*i/steps;
                    if(!used[crossed])addPoint(crossed);
                }
            }
            addPoint(point);
        }

        private void addPoint(int point) {
            points[length++] = point;
            used[point] = true;
            getChildAt(point).setSelected(true);
            performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            invalidate();
        }

        void clear() {
            Arrays.fill(points, 0);
            Arrays.fill(used, false);
            length = 0;
            dragging = false;
            for (int point = 0; point < grid*grid; point++) getChildAt(point).setSelected(false);
            invalidate();
        }

        char[] value() {
            char[] value = new char[length];
            for (int index = 0; index < length; index++) value[index] = (char) ('a' + points[index]);
            return value;
        }

        private float x(int point) {
            return (point % grid + .5f) * (getWidth() / grid);
        }

        private float y(int point) {
            return (point / grid + .5f) * (getHeight() / grid);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            paint.setColor(0xd9ffffff);
            paint.setStrokeWidth(dp(4));
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (int index = 1; index < length; index++) {
                int from = points[index - 1];
                int to = points[index];
                canvas.drawLine(x(from), y(from), x(to), y(to), paint);
            }
            if (dragging && length != 0) {
                int from = points[length - 1];
                canvas.drawLine(x(from), y(from), x, y, paint);
            }
        }

        private final class Dot extends View {
            private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);

            Dot() {
                super(activity);
            }

            @Override protected void onDraw(Canvas canvas) {
                super.onDraw(canvas);
                float centerX = getWidth() / 2f;
                float centerY = getHeight() / 2f;
                if (isSelected() || isFocused()) {
                    ink.setColor(0x40ffffff);
                    canvas.drawCircle(centerX, centerY, dp(19), ink);
                }
                ink.setColor(isSelected() ? 0xffffffff : 0x8cffffff);
                canvas.drawCircle(centerX, centerY, dp(isSelected() ? 8 : 5.5f), ink);
            }

            @Override protected void drawableStateChanged() {
                super.drawableStateChanged();
                invalidate();
            }
        }
    }
}
