package com.cleanframe.philips;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Only catalogue-listed Apple media may bypass the local asset loader. */
final class AerialSources {
    private final Set<String> resources = new HashSet<>();
    AerialSources(Context context) throws Exception {
        try (InputStream input = context.getAssets().open("home/assets/aerials.js")) {
            String text = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8)).lines().collect(Collectors.joining("\n"));
            JSONArray rows = new JSONArray(text.substring(text.indexOf('['), text.lastIndexOf(']') + 1));
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                for (String key : new String[]{"video", "preview"}) {
                    String url = row.optString(key); if (apple(url)) resources.add(url);
                }
            }
        }
    }
    static boolean apple(String value) {
        try {
            java.net.URI uri = new java.net.URI(value);
            return "https".equals(uri.getScheme()) && "sylvan.apple.com".equals(uri.getHost())
                    && uri.getPort() == -1 && uri.getUserInfo() == null && uri.getFragment() == null;
        } catch (Exception ignored) { return false; }
    }
    boolean permits(String method, String url) { return "GET".equals(method) && resources.contains(url); }
}
