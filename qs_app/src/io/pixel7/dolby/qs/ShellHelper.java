package io.pixel7.dolby.qs;

import java.io.BufferedReader;
import java.io.InputStreamReader;

final class ShellHelper {
    static final String CTL = "/data/adb/modules/DolbyAtmosPixel7/dolby_ctl.sh";

    static class Result {
        final int code;
        final String out;
        Result(int code, String out) {
            this.code = code;
            this.out = out == null ? "" : out.trim();
        }
    }

    static Result runRoot(String cmd) {
        try {
            Process p = new ProcessBuilder("su", "-c", cmd)
                .redirectErrorStream(true)
                .start();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) {
                if (sb.length() > 0) sb.append('\n');
                sb.append(line);
            }
            int code = p.waitFor();
            return new Result(code, sb.toString());
        } catch (Throwable t) {
            return new Result(-1, String.valueOf(t.getMessage()));
        }
    }

    static String modeLabel(String id) {
        if (id == null) return "Dynamic";
        switch (id) {
            case "cinema":
            case "movie": return "Cinema";
            case "music": return "Music Pro";
            case "bass": return "Bass Extreme";
            case "game": return "Game FPS";
            case "voice": return "Voice / Pod";
            case "concert": return "Concert Hall";
            case "night": return "Night Mode";
            case "flat": return "Studio Flat";
            case "custom": return "Custom";
            default: return "Dynamic";
        }
    }

    static String[] readState() {
        // Returns [enabled ("1"/"0"), modeId, ok ("1"/"0")]
        Result r = runRoot("cat /data/adb/dolby_pixel7_backup/config.env 2>/dev/null || cat /data/adb/modules/DolbyAtmosPixel7/config.env 2>/dev/null");
        if (r.code != 0 || r.out.isEmpty()) {
            return new String[]{"0", "dynamic", "0"};
        }
        String en = "1";
        String mode = "dynamic";
        for (String line : r.out.split("\n")) {
            if (line.startsWith("ENABLED=")) en = line.substring(8).trim();
            else if (line.startsWith("MODE=")) mode = line.substring(5).trim();
        }
        return new String[]{en, mode, "1"};
    }
}
