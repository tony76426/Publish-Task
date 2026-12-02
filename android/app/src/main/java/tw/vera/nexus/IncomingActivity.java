package tw.vera.nexus;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.UUID;

/**
 * Native, lock-screen-safe incoming call UI. Uses the owner-supplied VERA reference
 * for its portrait, and native drawable/text controls for the working actions.
 * Incoming acceptance, nonce, backend receipts and Firebase code are unchanged.
 */
public final class IncomingActivity extends Activity {
    private static final int NAVY = Color.rgb(20, 42, 68);
    private static final int MUTED = Color.rgb(88, 110, 141);
    private static final int ICE = Color.rgb(234, 241, 253);
    private static final int GOLD = Color.rgb(226, 187, 104);
    private final Handler timer = new Handler(Looper.getMainLooper());
    private long id;
    private TextView remaining, status;
    private LinearLayout answer;
    private boolean unlocking;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!ReminderReceiver.active(IncomingActivity.this, id)) {
                ReminderReceiver.finishCall(IncomingActivity.this, id, "missed");
                finish();
                return;
            }
            long seconds = Math.max(1, (id + ReminderReceiver.RING_MS
                    - System.currentTimeMillis() + 999) / 1000);
            remaining.setText("◷  " + seconds + " 秒");
            timer.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        id = getIntent().getLongExtra("id", 0);
        if (!ReminderReceiver.active(this, id)) { finish(); return; }
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(ICE);
        getWindow().setNavigationBarColor(ICE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        buildScreen();
        timer.post(tick);
        if (getIntent().getBooleanExtra("answer", false)) timer.post(this::accept);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private TextView text(String message, int sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(message);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    private GradientDrawable pill(int fill, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) shape.setStroke(dp(1), stroke);
        return shape;
    }

    private void place(LinearLayout parent, View view, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(top);
        parent.addView(view, p);
    }

    private void centered(LinearLayout parent, View view, int size, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(size), dp(size));
        p.gravity = Gravity.CENTER_HORIZONTAL;
        p.topMargin = dp(top);
        parent.addView(view, p);
    }

    private void buildScreen() {
        FrameLayout canvas = new FrameLayout(this);
        canvas.addView(new AtmosphereView(), new FrameLayout.LayoutParams(-1, -1));

        ScrollView scroller = new ScrollView(this);
        scroller.setFillViewport(true);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(18), dp(16), dp(18), dp(22));
        scroller.addView(root);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER);
        TextView symbol = text("V", 38, NAVY, true);
        symbol.setTypeface(Typeface.create("sans-serif-light", Typeface.ITALIC));
        symbol.setTextColor(GOLD);
        brand.addView(symbol);
        TextView name = text("VERA", 40, NAVY, false);
        name.setLetterSpacing(.17f);
        LinearLayout.LayoutParams n = new LinearLayout.LayoutParams(-2, -2);
        n.leftMargin = dp(12);
        brand.addView(name, n);
        place(root, brand, 6);

        TextView tagline = text("──  AI 私人秘書  ──", 15, MUTED, false);
        tagline.setLetterSpacing(.16f);
        place(root, tagline, 5);

        int heightDp = Math.round(getResources().getDisplayMetrics().heightPixels
                / getResources().getDisplayMetrics().density);
        int portraitSize = Math.min(226, Math.max(166, (int)(heightDp * .285f)));
        centered(root, new PortraitView(), portraitSize, 23);

        SharedPreferences prefs = ReminderReceiver.prefs(this);
        String kind = prefs.getString("activeKind", "");
        String chip = kind.endsWith("test") ? "▣  來電預覽・測試提醒"
                : kind.equals("daily") ? "▣  來電預覽・每日提醒"
                : "▣  來電預覽・工作提醒";
        TextView chipView = text(chip, 15, NAVY, false);
        chipView.setPadding(dp(15), dp(9), dp(15), dp(9));
        chipView.setBackground(pill(0xC9F9FCFF, 0xCCFFFFFF, 32));
        chipView.setElevation(dp(3));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        cp.topMargin = dp(18);
        root.addView(chipView, cp);

        TextView title = text("VERA 來電", 36, NAVY, true);
        place(root, title, 16);
        TextView prompt = text("你有一項待確認的工作事項", 19, NAVY, false);
        place(root, prompt, 8);
        TextView description = text("接聽後可進入語音討論", 19, NAVY, false);
        place(root, description, 8);

        remaining = text("", 15, MUTED, false);
        remaining.setPadding(dp(17), dp(7), dp(17), dp(7));
        remaining.setBackground(pill(0xB5F5F9FF, 0xA8FFFFFF, 24));
        LinearLayout.LayoutParams clock = new LinearLayout.LayoutParams(-2, -2);
        clock.gravity = Gravity.CENTER_HORIZONTAL;
        clock.topMargin = dp(20);
        root.addView(remaining, clock);

        status = text("", 13, NAVY, false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setMinHeight(dp(21));
        place(root, status, 4);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout reject = actionColumn("拒絕", true);
        answer = actionColumn("接聽", false);
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, -2, 1);
        LinearLayout.LayoutParams r = new LinearLayout.LayoutParams(0, -2, 1);
        actions.addView(reject, l);
        actions.addView(answer, r);
        place(root, actions, 14);
        reject.setOnClickListener(v -> decline());
        answer.setOnClickListener(v -> accept());

        FrameLayout.LayoutParams content = new FrameLayout.LayoutParams(-1, -1);
        canvas.addView(scroller, content);
        setContentView(canvas);
    }

    private LinearLayout actionColumn(String label, boolean decline) {
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setGravity(Gravity.CENTER);
        column.setFocusable(true);
        column.setClickable(true);
        column.setContentDescription(label + " VERA 來電");
        column.setPadding(dp(2), dp(6), dp(2), dp(5));

        FrameLayout circle = new FrameLayout(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                decline ? new int[]{0xFFFFB2AE, 0xFFF36A70, 0xFFE64F59}
                        : new int[]{0xFFABF2C8, 0xFF4CCF92, 0xFF23B674});
        bg.setShape(GradientDrawable.OVAL);
        bg.setStroke(dp(2), 0xFFF6FBFF);
        circle.setBackground(bg);
        circle.setElevation(dp(7));
        ImageView icon = new ImageView(this);
        icon.setImageResource(android.R.drawable.sym_action_call);
        icon.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        if (decline) icon.setRotation(135f);
        FrameLayout.LayoutParams glyph = new FrameLayout.LayoutParams(
                dp(40), dp(40), Gravity.CENTER);
        circle.addView(icon, glyph);
        LinearLayout.LayoutParams circleLp = new LinearLayout.LayoutParams(dp(84), dp(84));
        circleLp.gravity = Gravity.CENTER_HORIZONTAL;
        column.addView(circle, circleLp);

        TextView caption = text(label, 18, NAVY, false);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-2, -2);
        cp.gravity = Gravity.CENTER_HORIZONTAL;
        cp.topMargin = dp(13);
        column.addView(caption, cp);
        return column;
    }

    private final class PortraitView extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Bitmap bitmap;
        PortraitView() {
            super(IncomingActivity.this);
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inScaled = false;
            bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.vera_portrait, opts);
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setContentDescription("VERA AI 私人秘書形象");
        }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float cx = getWidth() / 2f, cy = getHeight() / 2f;
            float radius = Math.min(cx, cy) - dp(7);
            p.reset(); p.setAntiAlias(true);
            p.setColor(0x80FFFFFF); p.setShadowLayer(dp(12), 0, dp(1), 0xA1FFFFFF);
            c.drawCircle(cx, cy, radius + dp(3), p);
            p.clearShadowLayer();
            c.save();
            Path round = new Path();
            round.addCircle(cx, cy, radius, Path.Direction.CW);
            c.clipPath(round);
            if (bitmap != null) {
                p.setFilterBitmap(true);
                android.graphics.ColorMatrix sat = new android.graphics.ColorMatrix();
                sat.setSaturation(1.12f);
                android.graphics.ColorMatrix contrast = new android.graphics.ColorMatrix(new float[]{
                    1.10f,0,0,0,-12.75f, 0,1.10f,0,0,-12.75f, 0,0,1.10f,0,-12.75f, 0,0,0,1,0});
                sat.postConcat(contrast);
                p.setColorFilter(new android.graphics.ColorMatrixColorFilter(sat));
                c.drawBitmap(bitmap, null, new RectF(cx-radius, cy-radius, cx+radius, cy+radius), p);
                p.setColorFilter(null);
            }
            c.restore();
            p.reset();p.setAntiAlias(true);
            p.setColor(GOLD);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(1.5f));
            c.drawCircle(cx, cy, radius, p);
        }
    }

    private final class AtmosphereView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        AtmosphereView() { super(IncomingActivity.this); }
        @Override protected void onDraw(Canvas c) {
            super.onDraw(c);
            float w = getWidth(), h = getHeight();
            paint.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{0xFFD7E7FA, 0xFFF5F8FF, 0xFFD5E3F8, 0xFFE4EFFC},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, paint);
            paint.setShader(null);
            Path left = new Path();
            left.moveTo(0, 0);
            left.cubicTo(w*.34f,h*.08f,-w*.22f,h*.3f,0,h*.55f);
            left.cubicTo(w*.17f,h*.68f,-w*.13f,h*.86f,0,h);
            left.lineTo(0,0);
            paint.setColor(0x65FFFFFF);paint.setStyle(Paint.Style.FILL);
            c.drawPath(left, paint);
            Path edge = new Path();
            edge.moveTo(w, h*.07f);
            edge.cubicTo(w*.72f,h*.2f,w*1.13f,h*.49f,w*.93f,h*.69f);
            edge.cubicTo(w*.72f,h*.9f,w*.99f,h*.95f,w,h);
            paint.setColor(0x47FFFFFF);c.drawPath(edge,paint);
            Path rim = new Path();
            rim.moveTo(w*.17f,0);
            rim.cubicTo(w*.11f,h*.12f,-w*.15f,h*.14f,0,h*.2f);
            paint.setColor(0x55F3D49E);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(1f));
            c.drawPath(rim,paint);
            Path bottom = new Path();
            bottom.moveTo(0,h*.91f);
            bottom.cubicTo(w*.29f,h*1.02f,w*.68f,h*.96f,w,h*.91f);
            paint.setColor(0xA1FFFFFF);
            paint.setStrokeWidth(dp(1.5f));
            c.drawPath(bottom,paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void decline() {
        ReminderReceiver.finishCall(this, id, "declined");
        finish();
    }

    private void accept() {
        if (unlocking) return;
        if (!ReminderReceiver.active(this, id)) { finish(); return; }
        KeyguardManager lock = getSystemService(KeyguardManager.class);
        if (lock == null || !lock.isKeyguardLocked()) { open(); return; }
        unlocking = true;
        answer.setEnabled(false);
        status.setText("解鎖手機後繼續");
        lock.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
            @Override public void onDismissSucceeded() { open(); }
            @Override public void onDismissCancelled() { retryUnlock(); }
            @Override public void onDismissError() { retryUnlock(); }
        });
    }

    private void retryUnlock() {
        unlocking = false;
        answer.setEnabled(true);
        status.setText("請解鎖手機並接聽");
    }

    private void open() {
        if (!ReminderReceiver.active(this, id)) { finish(); return; }
        SharedPreferences prefs = ReminderReceiver.prefs(this);
        String kind = prefs.getString("activeKind", "daily");
        String event = prefs.getString("activeEvent", "");
        String nonce = UUID.randomUUID().toString();
        if (!prefs.edit().putString("acceptNonce", nonce).putString("acceptEvent", event).commit()) {
            retryUnlock();
            status.setText("無法保存接聽，請再試一次");
            return;
        }
        ReminderReceiver.finishCall(this, id, "opened");
        startActivity(new Intent(this, MainActivity.class).setAction(ReminderReceiver.OPEN)
                .putExtra("reminder_kind", kind).putExtra("accept_nonce", nonce)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        finish();
    }

    @Override public void onBackPressed() { decline(); }
    @Override protected void onDestroy() {
        timer.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
