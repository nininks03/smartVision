package com.example.echovision;

import android.content.Context;
import android.graphics.Bitmap;

import android.content.res.AssetFileDescriptor;

import org.tensorflow.lite.Interpreter;

import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;

public class FaceEmbedder {

    private static final int DEFAULT_INPUT_SIZE = 112;

    private final Interpreter interpreter;
    private final int inputSize;
    private final int embeddingSize;

    public FaceEmbedder(Context context, String assetModelFileName) throws IOException {
        this(context, assetModelFileName, DEFAULT_INPUT_SIZE);
    }

    public FaceEmbedder(Context context, String assetModelFileName, int inputSize) throws IOException {
        this.inputSize = inputSize;
        this.interpreter = new Interpreter(loadModelBuffer(context, assetModelFileName));

        int[] outShape = interpreter.getOutputTensor(0).shape();
        if (outShape.length == 2) {
            this.embeddingSize = outShape[1];
        } else if (outShape.length == 1) {
            this.embeddingSize = outShape[0];
        } else {
            throw new IllegalStateException("Unexpected output tensor shape");
        }
    }

    public int getEmbeddingSize() {
        return embeddingSize;
    }

    public float[] embed(Bitmap faceBitmap) {
        if (faceBitmap == null)
            throw new IllegalArgumentException("faceBitmap is null");

        Bitmap scaled = Bitmap.createScaledBitmap(faceBitmap, inputSize, inputSize, true);
        ByteBuffer input = bitmapToFloatBuffer(scaled);

        float[][] output = new float[1][embeddingSize];
        interpreter.run(input, output);

        float[] emb = output[0];
        l2NormalizeInPlace(emb);
        return emb;
    }

    public static float cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null)
            return -1f;
        if (a.length != b.length)
            throw new IllegalArgumentException("Embedding sizes differ");

        float dot = 0f;
        float na = 0f;
        float nb = 0f;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        float denom = (float) (Math.sqrt(na) * Math.sqrt(nb));
        if (denom == 0f)
            return -1f;
        return dot / denom;
    }

    private ByteBuffer bitmapToFloatBuffer(Bitmap bitmap) {
        int bytesPerChannel = 4;
        int inputChannels = 3;

        ByteBuffer buffer = ByteBuffer.allocateDirect(1 * inputSize * inputSize * inputChannels * bytesPerChannel);
        buffer.order(ByteOrder.nativeOrder());
        buffer.rewind();

        int[] pixels = new int[inputSize * inputSize];
        bitmap.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize);

        for (int i = 0; i < pixels.length; i++) {
            int p = pixels[i];
            float r = ((p >> 16) & 0xFF);
            float g = ((p >> 8) & 0xFF);
            float b = (p & 0xFF);

            // MobileFaceNet-style normalization
            buffer.putFloat((r - 127.5f) / 128f);
            buffer.putFloat((g - 127.5f) / 128f);
            buffer.putFloat((b - 127.5f) / 128f);
        }

        buffer.rewind();
        return buffer;
    }

    private static void l2NormalizeInPlace(float[] v) {
        float sum = 0f;
        for (float x : v)
            sum += x * x;
        float norm = (float) Math.sqrt(sum);
        if (norm < 1e-12f)
            return;
        for (int i = 0; i < v.length; i++)
            v[i] = v[i] / norm;
    }

    private static ByteBuffer loadModelBuffer(Context context, String assetModelFileName) throws IOException {
        try {
            AssetFileDescriptor afd = context.getAssets().openFd(assetModelFileName);
            try (FileInputStream fis = new FileInputStream(afd.getFileDescriptor())) {
                FileChannel fileChannel = fis.getChannel();
                long startOffset = afd.getStartOffset();
                long declaredLength = afd.getDeclaredLength();
                ByteBuffer mapped = fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength);
                mapped.order(ByteOrder.nativeOrder());
                return mapped;
            } finally {
                afd.close();
            }
        } catch (Exception e) {
            // Fallback: works even if the asset is compressed.
            return loadAssetToByteBuffer(context, assetModelFileName);
        }
    }

    private static ByteBuffer loadAssetToByteBuffer(Context context, String assetModelFileName) throws IOException {
        try (InputStream is = context.getAssets().open(assetModelFileName);
                ByteArrayOutputStream bos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = is.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            byte[] bytes = bos.toByteArray();
            ByteBuffer direct = ByteBuffer.allocateDirect(bytes.length);
            direct.order(ByteOrder.nativeOrder());
            direct.put(bytes);
            direct.rewind();
            return direct;
        }
    }
}
