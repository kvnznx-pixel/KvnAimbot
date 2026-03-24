package com.kvn.aimbot;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.accessibility.AccessibilityNodeInfo;
import android.accessibilityservice.GestureDescription;
import android.accessibilityservice.AccessibilityService;
import android.graphics.Path;
import java.nio.ByteBuffer;

public class AimService extends Service {

    // Resolución OPPO A58 landscape
    private static final int SCREEN_W = 2400;
    private static final int SCREEN_H = 1080;

    // Zona de búsqueda del círculo rojo
    private static final int SEARCH_L = 500;
    private static final int SEARCH_R = 1800;
    private static final int SEARCH_T = 100;
    private static final int SEARCH_B = 850;

    // Centro de la mira
    private static final float CENTER_X = 1150;
    private static final float CENTER_Y = 480;

    // Agresividad del headlock
    private static final float AGRESIVIDAD = 0.85f;

    private MediaProjection mProjection;
    private VirtualDisplay mVirtualDisplay;
    private ImageReader mImageReader;
    private Handler mHandler;
    private boolean running = false;

    @Override
    public void onCreate() {
        super.onCreate();
        mHandler = new Handler(Looper.getMainLooper());
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        int resultCode = intent.getIntExtra("resultCode", -1);
        Intent data = intent.getParcelableExtra("data");

        Notification notification = new Notification.Builder(this, "kvn_channel")
            .setContentTitle("KVN Aimbot")
            .setContentText("Activo 🔥")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build();
        startForeground(1, notification);

        MediaProjectionManager mgr = (MediaProjectionManager)
            getSystemService(MEDIA_PROJECTION_SERVICE);
        mProjection = mgr.getMediaProjection(resultCode, data);

        startCapture();
        return START_STICKY;
    }

    private void startCapture() {
        mImageReader = ImageReader.newInstance(SCREEN_W, SCREEN_H,
            PixelFormat.RGBA_8888, 2);

        mVirtualDisplay = mProjection.createVirtualDisplay(
            "kvn_capture", SCREEN_W, SCREEN_H, 320,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            mImageReader.getSurface(), null, null
        );

        running = true;
        new Thread(this::detectionLoop).start();
    }

    private void detectionLoop() {
        while (running) {
            try {
                Image image = mImageReader.acquireLatestImage();
                if (image == null) {
                    Thread.sleep(10);
                    continue;
                }

                // Procesar imagen en busca del círculo rojo
                int[] result = detectarRojo(image);
                image.close();

                if (result != null) {
                    int targetX = result[0];
                    int targetY = result[1];
                    moverMira(targetX, targetY);
                }

                Thread.sleep(5); // ~200 FPS máximo

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private int[] detectarRojo(Image image) {
        Image.Plane[] planes = image.getPlanes();
        ByteBuffer buffer = planes[0].getBuffer();
        int pixelStride = planes[0].getPixelStride();
        int rowStride = planes[0].getRowStride();

        int sumX = 0, sumY = 0, count = 0;
        int minY = SCREEN_H;

        // Buscar píxeles rojos en zona central
        for (int y = SEARCH_T; y < SEARCH_B; y += 3) {
            for (int x = SEARCH_L; x < SEARCH_R; x += 3) {
                int offset = y * rowStride + x * pixelStride;
                if (offset + 3 >= buffer.limit()) continue;

                int r = buffer.get(offset) & 0xFF;
                int g = buffer.get(offset + 1) & 0xFF;
                int b = buffer.get(offset + 2) & 0xFF;

                // Detectar círculo rojo
                if (r >= 180 && g <= 60 && b <= 60) {
                    sumX += x;
                    sumY += y;
                    count++;
                    if (y < minY) minY = y;
                }
            }
        }

        if (count >= 5) {
            int avgX = sumX / count;
            // Apuntar a la cabeza (arriba del círculo rojo)
            int headY = minY - 55;
            return new int[]{avgX, Math.max(SEARCH_T, headY)};
        }

        return null;
    }

    private void moverMira(int targetX, int targetY) {
        // Calcular movimiento proporcional
        float dx = (targetX - CENTER_X) * AGRESIVIDAD;
        float dy = (targetY - CENTER_Y) * AGRESIVIDAD;

        float endX = Math.max(SEARCH_L, Math.min(SEARCH_R, CENTER_X + dx));
        float endY = Math.max(SEARCH_T, Math.min(SEARCH_B, CENTER_Y + dy));

        // Usar AccessibilityService para movimiento instantáneo
        // Mucho más rápido que ADB
        Path path = new Path();
        path.moveTo(CENTER_X, CENTER_Y);
        path.lineTo(endX, endY);

        GestureDescription.Builder builder = new GestureDescription.Builder();
        builder.addStroke(new GestureDescription.StrokeDescription(path, 0, 50));

        // Ejecutar gesto via AccessibilityService
        KvnAccessibilityService service = KvnAccessibilityService.getInstance();
        if (service != null) {
            service.dispatchGesture(builder.build(), null, null);
        }
    }

    @Override
    public void onDestroy() {
        running = false;
        if (mVirtualDisplay != null) mVirtualDisplay.release();
        if (mProjection != null) mProjection.stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
            "kvn_channel", "KVN Aimbot", NotificationManager.IMPORTANCE_LOW);
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE))
            .createNotificationChannel(channel);
    }
}
