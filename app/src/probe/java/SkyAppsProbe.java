import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Looper;
import android.util.Base64;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStreamReader;
import java.io.PrintWriter;

/** Runs as the ADB shell user, using the same context setup as the bundled scrcpy server. */
public final class SkyAppsProbe {
    private static String encode(byte[] data) {
        return Base64.encodeToString(data, Base64.NO_WRAP);
    }

    private static long apkSize(ApplicationInfo app) {
        long total = 0L;
        if (app.sourceDir != null) {
            File base = new File(app.sourceDir);
            if (base.isFile()) total += base.length();
        }
        if (app.splitSourceDirs != null) {
            for (String path : app.splitSourceDirs) {
                if (path != null) {
                    File split = new File(path);
                    if (split.isFile()) total += split.length();
                }
            }
        }
        return total > 0L ? total : -1L;
    }

    private static int minSdk(ApplicationInfo app) {
        if (Build.VERSION.SDK_INT >= 24) {
            return app.minSdkVersion > 0 ? app.minSdkVersion : -1;
        }
        return -1;
    }

    private static String safeVersionName(PackageManager pm, String packageName) {
        try {
            PackageInfo info = pm.getPackageInfo(packageName, 0);
            if (info != null && info.versionName != null) {
                return encode(info.versionName.getBytes("UTF-8"));
            }
        } catch (Exception ignored) { }
        return "";
    }

    private static Intent launcher(PackageManager pm, String packageName, boolean television) {
        Intent intent = television ? pm.getLeanbackLaunchIntentForPackage(packageName)
                : pm.getLaunchIntentForPackage(packageName);
        if (intent == null) intent = television ? pm.getLaunchIntentForPackage(packageName)
                : pm.getLeanbackLaunchIntentForPackage(packageName);
        return intent;
    }

    public static void main(String[] args) throws Exception {
        Looper.prepareMainLooper();
        Class.forName("com.genymobile.scrcpy.Workarounds").getMethod("apply").invoke(null);
        Context context = (Context) Class.forName("com.genymobile.scrcpy.FakeContext")
                .getMethod("get").invoke(null);
        PackageManager pm = context.getPackageManager();
        boolean television = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK);
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
        PrintWriter output = new PrintWriter(System.out, true);
        output.println("READY");
        String command;
        while ((command = input.readLine()) != null) {
            if (command.equals("LIST")) {
                for (ApplicationInfo app : pm.getInstalledApplications(PackageManager.GET_DISABLED_COMPONENTS)) {
                    String label = pm.getApplicationLabel(app).toString();
                    Intent launch = launcher(pm, app.packageName, television);
                    if (launch != null && launch.getComponent() != null) {
                        try {
                            label = pm.getActivityInfo(launch.getComponent(), 0).loadLabel(pm).toString();
                        } catch (PackageManager.NameNotFoundException ignored) { }
                    }
                    long size = apkSize(app);
                    int sdk = minSdk(app);
                    String ver = safeVersionName(pm, app.packageName);
                    output.println("APP\t" + app.packageName + "\t" + encode(label.getBytes("UTF-8"))
                            + "\t" + ((app.flags & ApplicationInfo.FLAG_SYSTEM) != 0 ? "1" : "0")
                            + "\t" + (app.enabled ? "1" : "0")
                            + "\t" + size
                            + "\t" + sdk
                            + "\t" + ver);
                }
                output.println("END");
            } else if (command.startsWith("ICON\t")) {
                String name = command.substring(5);
                try {
                    ApplicationInfo app = pm.getApplicationInfo(name, PackageManager.GET_DISABLED_COMPONENTS);
                    Intent intent = launcher(pm, name, television);
                    Drawable icon = intent == null ? pm.getApplicationIcon(app) : pm.getActivityIcon(intent);
                    Bitmap image = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
                    icon.setBounds(0, 0, 96, 96);
                    icon.draw(new Canvas(image));
                    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                    image.compress(Bitmap.CompressFormat.PNG, 100, bytes);
                    image.recycle();
                    output.println("ICON\t" + encode(bytes.toByteArray()));
                } catch (Exception e) {
                    output.println("ERROR");
                }
            } else if (command.equals("QUIT")) {
                break;
            }
        }
    }
}
