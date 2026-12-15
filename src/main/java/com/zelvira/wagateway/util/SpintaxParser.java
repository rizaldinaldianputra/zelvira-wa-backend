package com.zelvira.wagateway.util;

import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SpintaxParser {

    private static final Random random = new Random();

    public static String parse(String text) {
        if (text == null)
            return null;

        Pattern pattern = Pattern.compile("\\{([^{}]+)\\}");
        Matcher matcher = pattern.matcher(text);

        StringBuffer sb = new StringBuffer();
        while (matcher.find()) {
            String match = matcher.group(1);
            String[] options = match.split("\\|");
            String selected = options[random.nextInt(options.length)];
            matcher.appendReplacement(sb, Matcher.quoteReplacement(selected));
        }
        matcher.appendTail(sb);

        // Handle nested spintax by calling recursively until no braces are found
        String result = sb.toString();
        if (result.matches(".*\\{([^{}]+)\\}.*")) {
            return parse(result);
        }

        return result;
    }
}
