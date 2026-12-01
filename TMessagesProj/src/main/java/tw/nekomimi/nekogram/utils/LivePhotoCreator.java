package tw.nekomimi.nekogram.utils;

import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import tw.nekomimi.nekogram.NekoConfig;

/**
 * Creates Motion Photo / Live Photo files combining a JPEG image and an MP4 video
 * with manufacturer-specific XMP metadata (Google, Oppo, Vivo, or Legacy).
 */
public class LivePhotoCreator {

    public static final int MODE_AUTO = 0;
    public static final int MODE_GOOGLE = 1;
    public static final int MODE_OPPO = 2;
    public static final int MODE_VIVO = 3;
    public static final int MODE_LEGACY = 4;

    private static final String XMP_HEADER = "http://ns.adobe.com/xap/1.0/\0";

    public static int resolveMode() {
        int configured = NekoConfig.livePhotoMode.Int();
        if (configured != MODE_AUTO) {
            return configured;
        }
        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER.toLowerCase(Locale.ROOT) : "";
        if (manufacturer.contains("oppo") || manufacturer.contains("oneplus") || manufacturer.contains("realme")) {
            return MODE_OPPO;
        }
        if (manufacturer.contains("vivo") || manufacturer.contains("iqoo")) {
            return MODE_VIVO;
        }
        if (manufacturer.contains("google")) {
            return MODE_GOOGLE;
        }
        return MODE_GOOGLE;
    }

    public static boolean createLivePhoto(File jpegFile, File mp4File, File outputFile) {
        return createLivePhoto(jpegFile, mp4File, outputFile, resolveMode());
    }

    public static boolean createLivePhoto(File jpegFile, File mp4File, File outputFile, int mode) {
        if (jpegFile == null || !jpegFile.exists() || mp4File == null || !mp4File.exists() || outputFile == null) {
            return false;
        }
        try {
            byte[] jpegBytes = readAllBytes(jpegFile);
            byte[] mp4Bytes = readAllBytes(mp4File);
            if (jpegBytes.length < 4 || (jpegBytes[0] & 0xFF) != 0xFF || (jpegBytes[1] & 0xFF) != 0xD8) {
                return false;
            }
            String xmp = buildXmp(mode, mp4Bytes.length);
            byte[] xmpSegment = buildApp1XmpSegment(xmp);

            try (FileOutputStream fos = new FileOutputStream(outputFile)) {
                // Write SOI (0xFF, 0xD8)
                fos.write(jpegBytes, 0, 2);
                // Write XMP APP1 segment
                fos.write(xmpSegment);
                // Write remaining JPEG data
                fos.write(jpegBytes, 2, jpegBytes.length - 2);
                // Append MP4 video bytes
                fos.write(mp4Bytes);
                fos.flush();
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String buildXmp(int mode, int mp4Length) {
        switch (mode) {
            case MODE_OPPO:
                return "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">"
                        + "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">"
                        + "<rdf:Description rdf:about=\"\" "
                        + "xmlns:GCamera=\"http://ns.google.com/photos/1.0/camera/\" "
                        + "xmlns:OpCamera=\"http://ns.oppo.com/photos/1.0/camera/\" "
                        + "GCamera:MotionPhoto=\"1\" "
                        + "GCamera:MotionPhotoVersion=\"1\" "
                        + "GCamera:MicroVideo=\"1\" "
                        + "GCamera:MicroVideoVersion=\"1\" "
                        + "GCamera:MicroVideoOffset=\"" + mp4Length + "\" "
                        + "OpCamera:LivePhoto=\"1\"/>"
                        + "</rdf:RDF></x:xmpmeta>";
            case MODE_VIVO:
                return "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">"
                        + "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">"
                        + "<rdf:Description rdf:about=\"\" "
                        + "xmlns:GCamera=\"http://ns.google.com/photos/1.0/camera/\" "
                        + "xmlns:VivoCamera=\"http://ns.vivo.com/photos/1.0/camera/\" "
                        + "GCamera:MotionPhoto=\"1\" "
                        + "GCamera:MotionPhotoVersion=\"1\" "
                        + "GCamera:MicroVideo=\"1\" "
                        + "GCamera:MicroVideoVersion=\"1\" "
                        + "GCamera:MicroVideoOffset=\"" + mp4Length + "\" "
                        + "VivoCamera:LivePhoto=\"1\"/>"
                        + "</rdf:RDF></x:xmpmeta>";
            case MODE_LEGACY:
                return "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">"
                        + "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">"
                        + "<rdf:Description rdf:about=\"\" "
                        + "xmlns:GCamera=\"http://ns.google.com/photos/1.0/camera/\" "
                        + "GCamera:MicroVideo=\"1\" "
                        + "GCamera:MicroVideoVersion=\"1\" "
                        + "GCamera:MicroVideoOffset=\"" + mp4Length + "\"/>"
                        + "</rdf:RDF></x:xmpmeta>";
            case MODE_GOOGLE:
            default:
                return "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\">"
                        + "<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\">"
                        + "<rdf:Description rdf:about=\"\" "
                        + "xmlns:GCamera=\"http://ns.google.com/photos/1.0/camera/\" "
                        + "xmlns:Container=\"http://ns.google.com/photos/1.0/container/\" "
                        + "xmlns:Item=\"http://ns.google.com/photos/1.0/container/item/\" "
                        + "GCamera:MotionPhoto=\"1\" "
                        + "GCamera:MotionPhotoVersion=\"1\" "
                        + "GCamera:MotionPhotoPresentationTimestampUs=\"0\">"
                        + "<Container:Directory><rdf:Seq>"
                        + "<rdf:li rdf:parseType=\"Resource\">"
                        + "<Container:Item Item:Mime=\"image/jpeg\" Item:Semantic=\"Primary\"/>"
                        + "</rdf:li>"
                        + "<rdf:li rdf:parseType=\"Resource\">"
                        + "<Container:Item Item:Mime=\"video/mp4\" Item:Semantic=\"MotionPhoto\" Item:Length=\"" + mp4Length + "\"/>"
                        + "</rdf:li>"
                        + "</rdf:Seq></Container:Directory>"
                        + "</rdf:Description>"
                        + "</rdf:RDF></x:xmpmeta>";
        }
    }

    private static byte[] buildApp1XmpSegment(String xmp) throws IOException {
        byte[] headerBytes = XMP_HEADER.getBytes(StandardCharsets.US_ASCII);
        byte[] xmpBytes = xmp.getBytes(StandardCharsets.UTF_8);
        int length = 2 + headerBytes.length + xmpBytes.length;
        ByteArrayOutputStream out = new ByteArrayOutputStream(length + 2);
        out.write(0xFF);
        out.write(0xE1);
        out.write((length >> 8) & 0xFF);
        out.write(length & 0xFF);
        out.write(headerBytes);
        out.write(xmpBytes);
        return out.toByteArray();
    }

    private static byte[] readAllBytes(File file) throws IOException {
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
}
