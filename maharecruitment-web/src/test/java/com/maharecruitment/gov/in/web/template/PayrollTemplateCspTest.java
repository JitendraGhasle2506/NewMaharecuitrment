package com.maharecruitment.gov.in.web.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/**
 * The site's Content-Security-Policy has script-src-attr 'none' and style-src-attr 'none': inline event attributes
 * (onchange, onclick, onsubmit ...), javascript: links and style="" attributes are silently ignored by the browser.
 * A payroll page that uses them looks fine in a render test but does nothing in the browser, so they are forbidden.
 */
class PayrollTemplateCspTest {

    private static final Pattern INLINE_EVENT = Pattern.compile("\\son[a-z]+\\s*=", Pattern.CASE_INSENSITIVE);
    private static final Pattern JAVASCRIPT_URL = Pattern.compile("javascript:", Pattern.CASE_INSENSITIVE);
    private static final Pattern STYLE_ATTRIBUTE = Pattern.compile("<[a-z][^>]*\\sstyle\\s*=", Pattern.CASE_INSENSITIVE);

    @Test
    void payrollTemplatesUseNoInlineEventHandlersJavascriptUrlsOrStyleAttributes() throws IOException {
        Path root = Path.of(System.getProperty("user.dir")).toAbsolutePath().normalize();
        Path directory = root.resolve("src/main/resources/templates/payroll");
        if (!Files.isDirectory(directory)) {
            directory = root.resolve("maharecruitment-web/src/main/resources/templates/payroll");
        }
        List<String> violations = new ArrayList<>();
        try (Stream<Path> files = Files.list(directory)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".html")).toList()) {
                String content = Files.readString(file);
                if (INLINE_EVENT.matcher(content).find()) {
                    violations.add(file.getFileName() + ": inline event attribute");
                }
                if (JAVASCRIPT_URL.matcher(content).find()) {
                    violations.add(file.getFileName() + ": javascript: URL");
                }
                if (STYLE_ATTRIBUTE.matcher(content).find()) {
                    violations.add(file.getFileName() + ": style attribute");
                }
            }
        }
        assertThat(violations).isEmpty();
    }
}
