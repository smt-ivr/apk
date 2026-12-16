package uk.smti.webapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.view.Gravity;
import android.text.InputType;
import android.util.Base64;
import android.widget.ImageView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import java.io.InputStream;

/** PIN-protected screen for changing the allowed sites without building a new APK. */
public class SettingsActivity extends Activity {

    private Config config;
    private LinearLayout siteRows;
    private static final int REQ_ICON = 21;
    private String[] pendingIcon;
    private ImageView pendingPreview;
    private EditText extraInput;
    private EditText pin1;
    private EditText pin2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = new Config(this);
        // Settings is only ever launched after the code (or master code) was verified, so it opens
        // even when no local code was set yet (that is exactly when the master code is needed).

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#F4F6FA"));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(16), dp(16), dp(16), dp(32));
        scroll.addView(col);

        String ver;
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { ver = "?"; }
        col.addView(note("גרסה " + ver));
        col.addView(note(engineDiagnostics()));

        col.addView(heading("אתרים"));
        col.addView(note("כל אתר מופיע כלחצן במסך הבית. גם תתי-האתרים שלו מותרים."));
        siteRows = new LinearLayout(this);
        siteRows.setOrientation(LinearLayout.VERTICAL);
        col.addView(siteRows);
        for (Config.Site s : config.sites) addSiteRow(s);
        Button add = new Button(this);
        add.setText("+ הוספת אתר");
        add.setOnClickListener(v -> addSiteRow(new Config.Site("", "", false)));
        col.addView(add);

        col.addView(heading("כתובות נוספות מורשות"));
        col.addView(note("לא מופיעות במסך הבית, אבל מותר לעבור אליהן (למשל אתר התחברות). שורה לכל כתובת."));
        extraInput = new EditText(this);
        extraInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_VARIATION_URI);
        extraInput.setMinLines(3);
        extraInput.setTextDirection(View.TEXT_DIRECTION_LTR);
        extraInput.setText(android.text.TextUtils.join("\n", config.extraDomains));
        col.addView(card(extraInput));

        col.addView(heading("שינוי קוד"));
        col.addView(note("השאר ריק כדי לא לשנות."));
        pin1 = pinField("קוד חדש");
        pin2 = pinField("שוב את הקוד החדש");
        LinearLayout pins = new LinearLayout(this);
        pins.setOrientation(LinearLayout.VERTICAL);
        pins.addView(pin1);
        pins.addView(pin2);
        col.addView(card(pins));

        col.addView(heading("חסימה ומצב מנהל"));
        col.addView(note("הודעה שתוצג כשנכנסים לכתובת חסומה (הודעה קצרה, לא מסך מלא)."));
        blockMsgField = new EditText(this);
        blockMsgField.setHint(Config.DEFAULT_BLOCK_MSG);
        blockMsgField.setText(config.blockMessage());
        blockMsgField.setSingleLine(true);
        col.addView(card(blockMsgField));
        final CheckBox admin = new CheckBox(this);
        admin.setText("מצב מנהל: בכתובת חסומה אפשר להוסיף אותה לרשימה בלחיצה (בלי קוד בכל פעם)");
        admin.setChecked(config.adminMode());
        admin.setOnCheckedChangeListener((b, on) -> config.setAdminMode(on));
        col.addView(admin);

        col.addView(heading("עדכון האפליקציה"));
        Button upd = new Button(this);
        upd.setText("בדיקת עדכון");
        upd.setOnClickListener(v -> Updater.check(this, true));
        col.addView(upd, full());

        col.addView(heading("דפדפן ברירת מחדל"));
        col.addView(note("כדי שקישורים מאפליקציות אחרות (וואטסאפ, ג׳ימייל וכו׳) ייפתחו כאן, הגדירו את האפליקציה כדפדפן ברירת המחדל."));
        Button defBrowser = new Button(this);
        defBrowser.setText(isDefaultBrowser() ? "זהו דפדפן ברירת המחדל ✓ (שינוי)" : "הגדרה כדפדפן ברירת מחדל");
        defBrowser.setOnClickListener(v -> requestDefaultBrowser());
        col.addView(defBrowser, full());

        col.addView(heading("פרטיות"));
        Button clear = new Button(this);
        clear.setText("ניקוי נתוני גלישה (עוגיות ואחסון)");
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("לנקות עוגיות, התחברויות ונתוני אתרים? ייתכן שתצטרך להתחבר מחדש לאתרים.")
                .setPositiveButton("ניקוי", (d, w) -> {
                    try { CookieManager.getInstance().removeAllCookies(null); CookieManager.getInstance().flush(); } catch (Exception ignored) { }
                    try { WebStorage.getInstance().deleteAllData(); } catch (Exception ignored) { }
                    toast("נוקה");
                })
                .setNegativeButton("ביטול", null)
                .show());
        col.addView(clear, full());

        Button save = new Button(this);
        save.setText("שמירה");
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams lp = full();
        lp.topMargin = dp(20);
        col.addView(save, lp);

        col.addView(heading("העברת הגדרות למכשיר/אפליקציה אחרת"));
        col.addView(note("ייצוא נותן קוד עם האתרים והקוד. באפליקציה החדשה בוחרים \"ייבוא\" ומדביקים אותו. (התחברויות ועוגיות לא עוברות בקוד — הן נשמרות רק בעדכון על אותו שם חבילה.)"));
        Button exportBtn = new Button(this);
        exportBtn.setText("ייצוא הגדרות (העתקת קוד)");
        exportBtn.setOnClickListener(v -> showExport());
        col.addView(exportBtn, full());
        Button importBtn = new Button(this);
        importBtn.setText("ייבוא הגדרות (הדבקת קוד)");
        importBtn.setOnClickListener(v -> showImport());
        col.addView(importBtn, full());

        Button reset = new Button(this);
        reset.setText("שחזור הגדרות המקור");
        reset.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setMessage("לחזור לאתרים ולקוד שהיו באפליקציה בהתקנה?")
                .setPositiveButton("כן", (d, w) -> {
                    config.restoreDefaults();
                    setResult(RESULT_OK);
                    finish();
                })
                .setNegativeButton("ביטול", null)
                .show());
        col.addView(reset, full());

        setContentView(scroll);
    }

    private void showExport() {
        String code = config.exportCode();
        final android.widget.EditText box = new android.widget.EditText(this);
        box.setText(code);
        box.setKeyListener(null);
        box.setTextSize(12);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        new AlertDialog.Builder(this)
                .setTitle("קוד ההגדרות")
                .setMessage("העתיקו את הקוד והדביקו אותו ב\"ייבוא\" באפליקציה החדשה.")
                .setView(box)
                .setPositiveButton("העתקה", (d, w) -> {
                    ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                            .setPrimaryClip(android.content.ClipData.newPlainText("settings", code));
                    android.widget.Toast.makeText(this, "הקוד הועתק", android.widget.Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("שיתוף", (d, w) -> {
                    android.content.Intent i = new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, code);
                    startActivity(android.content.Intent.createChooser(i, "שיתוף הקוד"));
                })
                .setNegativeButton("סגירה", null)
                .show();
    }

    private void showImport() {
        final android.widget.EditText box = new android.widget.EditText(this);
        box.setHint("הדביקו כאן את קוד ההגדרות");
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        new AlertDialog.Builder(this)
                .setTitle("ייבוא הגדרות")
                .setMessage("הדביקו קוד שנוצר ב\"ייצוא\". האתרים והקוד יוחלפו.")
                .setView(box)
                .setPositiveButton("ייבוא", (d, w) -> {
                    int n = config.importCode(box.getText().toString());
                    if (n >= 0) {
                        android.widget.Toast.makeText(this, "יובאו " + n + " אתרים", android.widget.Toast.LENGTH_LONG).show();
                        setResult(RESULT_OK);
                        finish();
                    } else {
                        android.widget.Toast.makeText(this, "הקוד לא תקין", android.widget.Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("ביטול", null)
                .show();
    }

    private void addSiteRow(Config.Site s) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);

        EditText title = new EditText(this);
        title.setHint("שם (למשל: שיעורים)");
        title.setSingleLine(true);
        title.setText(s.title);
        row.addView(title);

        EditText url = new EditText(this);
        url.setHint("כתובת (למשל: example.com)");
        url.setSingleLine(true);
        url.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        url.setTextDirection(View.TEXT_DIRECTION_LTR);
        url.setText(s.url);
        row.addView(url);

        CheckBox restrict = new CheckBox(this);
        restrict.setText("רק הנתיב הזה ולא כל האתר");
        restrict.setChecked(s.restrictPath);
        row.addView(restrict);

        final String[] iconHolder = new String[]{s.icon};
        LinearLayout iconRow = new LinearLayout(this);
        iconRow.setGravity(Gravity.CENTER_VERTICAL);
        final ImageView preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
        showIconPreview(preview, iconHolder[0]);
        iconRow.addView(preview, new LinearLayout.LayoutParams(dp(40), dp(40)));
        Button pick = new Button(this);
        pick.setText("בחירת תמונה");
        pick.setOnClickListener(v -> {
            pendingIcon = iconHolder;
            pendingPreview = preview;
            try {
                startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), REQ_ICON);
            } catch (Exception e) {
                toast("לא נמצאה אפליקציה לבחירת תמונה");
            }
        });
        iconRow.addView(pick);
        Button clearIcon = new Button(this);
        clearIcon.setText("איפוס");
        clearIcon.setOnClickListener(v -> { iconHolder[0] = null; showIconPreview(preview, null); });
        iconRow.addView(clearIcon);
        row.addView(iconRow);

        Button del = new Button(this);
        del.setText("הסרה");
        del.setTextColor(Color.parseColor("#B3261E"));
        row.addView(del, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View c = card(row);
        del.setOnClickListener(v -> siteRows.removeView(c));
        row.setTag(new Object[]{title, url, restrict, iconHolder});
        siteRows.addView(c);
    }

    private EditText blockMsgField;

    private void showIconPreview(ImageView iv, String b64) {
        if (b64 == null || b64.isEmpty()) {
            iv.setImageDrawable(null);
            iv.setBackgroundColor(Color.parseColor("#E3E8F0"));
            return;
        }
        try {
            byte[] b = Base64.decode(b64, Base64.DEFAULT);
            iv.setImageBitmap(BitmapFactory.decodeByteArray(b, 0, b.length));
            iv.setBackgroundColor(Color.TRANSPARENT);
        } catch (Exception e) {
            iv.setImageDrawable(null);
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_ICON || res != RESULT_OK || data == null || data.getData() == null || pendingIcon == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData())) {
            Bitmap src = BitmapFactory.decodeStream(in);
            if (src == null) { toast("תמונה לא תקינה"); return; }
            int side = Math.min(src.getWidth(), src.getHeight());
            int size = Math.min(128, side);
            Bitmap sq = Bitmap.createBitmap(src, (src.getWidth() - side) / 2, (src.getHeight() - side) / 2, side, side);
            Bitmap scaled = Bitmap.createScaledBitmap(sq, size, size, true);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            scaled.compress(Bitmap.CompressFormat.PNG, 100, out);
            pendingIcon[0] = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
            if (pendingPreview != null) showIconPreview(pendingPreview, pendingIcon[0]);
        } catch (Exception e) {
            toast("לא ניתן לטעון את התמונה");
        }
    }

    private boolean isDefaultBrowser() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                android.app.role.RoleManager rm = (android.app.role.RoleManager) getSystemService(ROLE_SERVICE);
                return rm != null && rm.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER);
            }
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com"));
            android.content.pm.ResolveInfo ri = getPackageManager().resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            return ri != null && getPackageName().equals(ri.activityInfo.packageName);
        } catch (Exception e) {
            return false;
        }
    }

    private void requestDefaultBrowser() {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                android.app.role.RoleManager rm = (android.app.role.RoleManager) getSystemService(ROLE_SERVICE);
                if (rm != null && rm.isRoleAvailable(android.app.role.RoleManager.ROLE_BROWSER)) {
                    if (rm.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER)) {
                        // already default: send to settings so they can change it
                        startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
                    } else {
                        startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER), 31);
                    }
                    return;
                }
            }
            startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (Exception ignored) { }
        }
    }

    private void save() {
        List<Config.Site> sites = new ArrayList<>();
        for (int i = 0; i < siteRows.getChildCount(); i++) {
            LinearLayout row = (LinearLayout) ((ViewGroup) siteRows.getChildAt(i)).getChildAt(0);
            Object[] f = (Object[]) row.getTag();
            String title = ((EditText) f[0]).getText().toString().trim();
            String rawUrl = ((EditText) f[1]).getText().toString().trim();
            if (rawUrl.isEmpty()) continue;
            String url = Config.normalizeUrl(rawUrl);
            if (url == null) {
                toast("כתובת לא תקינה: " + rawUrl);
                return;
            }
            if (title.isEmpty()) title = Config.hostOf(url);
            Config.Site site = new Config.Site(title, url, ((CheckBox) f[2]).isChecked());
            if (f.length > 3 && f[3] != null) site.icon = ((String[]) f[3])[0];
            sites.add(site);
        }
        if (sites.isEmpty()) {
            toast("צריך לפחות אתר אחד");
            return;
        }

        List<String> extra = new ArrayList<>();
        for (String line : extraInput.getText().toString().split("[\\n,\\s]+")) {
            line = line.trim();
            if (line.isEmpty()) continue;
            if (Config.normalizeUrl(line) == null) {
                toast("כתובת לא תקינה: " + line);
                return;
            }
            extra.add(line);
        }

        String p1 = pin1.getText().toString();
        String p2 = pin2.getText().toString();
        if (!p1.isEmpty() || !p2.isEmpty()) {
            if (p1.length() < 4) {
                toast("הקוד צריך להיות לפחות 4 ספרות");
                return;
            }
            if (!p1.equals(p2)) {
                toast("הקודים לא תואמים");
                return;
            }
            config.setPin(p1);
        }

        if (blockMsgField != null) config.setBlockMessage(blockMsgField.getText().toString());
        config.save(sites, extra);
        toast("נשמר");
        setResult(RESULT_OK);
        finish();
    }

    // ---------- small view helpers ----------

    private TextView heading(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(18);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setTextColor(Color.parseColor("#1B2430"));
        t.setPadding(0, dp(18), 0, dp(4));
        return t;
    }

    private TextView note(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(Color.parseColor("#6B7686"));
        t.setPadding(0, 0, 0, dp(8));
        return t;
    }

    /** Diagnostics: the browser-engine version and which X-Requested-With strip method is active. */
    private String engineDiagnostics() {
        StringBuilder sb = new StringBuilder("מנוע: ");
        try {
            android.content.pm.PackageInfo wv = android.webkit.WebView.getCurrentWebViewPackage();
            sb.append(wv != null ? ("Chrome " + wv.versionName) : "?");
        } catch (Throwable t) {
            sb.append("?");
        }
        boolean allow;
        try {
            allow = androidx.webkit.WebViewFeature.isFeatureSupported(
                    androidx.webkit.WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST);
        } catch (Throwable t) {
            allow = false;
        }
        sb.append(" · הסרת כותרת: ").append(allow ? "מקורית" : "מעקף");
        return sb.toString();
    }

    private EditText pinField(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        return e;
    }

    private View card(View inner) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(10));
        bg.setStroke(dp(1), Color.parseColor("#DDE3EC"));
        box.setBackground(bg);
        box.addView(inner, full());
        LinearLayout.LayoutParams lp = full();
        lp.bottomMargin = dp(10);
        box.setLayoutParams(lp);
        return box;
    }

    private LinearLayout.LayoutParams full() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
