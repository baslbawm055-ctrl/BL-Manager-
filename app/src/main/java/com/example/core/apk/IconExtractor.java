package com.example.core.apk;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import com.example.data.apk.APKInfo;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public class IconExtractor {

    public static File extractIconToFile(Context context, File apkFile, File destDir) {
        APKInfo info = APKInfoReader.readAPKInfo(context, apkFile);
        if (info == null || info.getAppIcon() == null) {
            return null;
        }

        Drawable drawable = info.getAppIcon();
        Bitmap bitmap = drawableToBitmap(drawable);

        if (bitmap == null) {
            return null;
        }

        if (!destDir.exists()) {
            destDir.mkdirs();
        }

        File outFile = new File(destDir, "icon_" + info.getPackageName() + ".png");
        try (FileOutputStream out = new FileOutputStream(outFile)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            return outFile;
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static Bitmap drawableToBitmap(Drawable drawable) {
        if (drawable == null) {
            return null;
        }

        if (drawable instanceof BitmapDrawable) {
            BitmapDrawable bitmapDrawable = (BitmapDrawable) drawable;
            if (bitmapDrawable.getBitmap() != null) {
                return bitmapDrawable.getBitmap();
            }
        }

        int width = drawable.getIntrinsicWidth();
        int height = drawable.getIntrinsicHeight();
        if (width <= 0) width = 192;
        if (height <= 0) height = 192;

        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
        drawable.draw(canvas);
        return bitmap;
    }
}
