package com.dlsc.gemsfx.util;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ResourceBundleManagerTest {

    private static final Pattern REQUIRED_KEY_LOOKUP_PATTERN = Pattern.compile(
            "ResourceBundleManager\\.getString\\(\\s*ResourceBundleManager\\.BundleType\\.([A-Z_]+)\\s*,\\s*\"([^\"]+)\"\\s*\\)");

    private static final Pattern FALLBACK_KEY_LOOKUP_PATTERN = Pattern.compile(
            "ResourceBundleManager\\.getString\\(\\s*ResourceBundleManager\\.BundleType\\.([A-Z_]+)\\s*,\\s*\"([^\"]+)\"\\s*,\\s*\"[^\"]*\"\\s*\\)");

    private Locale originalLocale;

    @Before
    public void setUp() {
        originalLocale = ResourceBundleManager.getLocale();
    }

    @After
    public void tearDown() {
        ResourceBundleManager.setLocale(originalLocale);
    }

    @Test
    public void missingKey_usesKeyAsDefaultFallback() {
        String value = ResourceBundleManager.getString("test-i18n", "missing.key");
        assertEquals("missing.key", value);
    }

    @Test
    public void missingKey_usesProvidedFallback() {
        String value = ResourceBundleManager.getString("test-i18n", "missing.key", "fallback value");
        assertEquals("fallback value", value);
    }

    @Test
    public void missingBundle_usesProvidedFallback() {
        String value = ResourceBundleManager.getString("missing-test-i18n", "greeting", "fallback value");
        assertEquals("fallback value", value);
    }

    @Test
    public void localeSwitch_loadsBundleForNewLocale() {
        ResourceBundleManager.setLocale(Locale.ENGLISH);
        assertEquals("hello-default", ResourceBundleManager.getString("test-i18n", "greeting"));

        ResourceBundleManager.setLocale(Locale.FRENCH);
        assertEquals("bonjour", ResourceBundleManager.getString("test-i18n", "greeting"));
    }

    @Test
    public void bundleTypeLookupAndFormat_areSupported() {
        ResourceBundleManager.setLocale(Locale.ENGLISH);

        assertEquals("fallback", ResourceBundleManager.BundleType.DURATION_PICKER.getString("missing.key", "fallback"));
        assertEquals("Hello Duke", ResourceBundleManager.format("test-i18n", "hello.pattern", "Duke"));
    }

    @Test
    public void requiredKeysWithoutFallback_existInBundleDomains() throws IOException {
        ResourceBundleManager.setLocale(Locale.ROOT);
        assertKeysExist(collectKeys(REQUIRED_KEY_LOOKUP_PATTERN));
    }

    @Test
    public void keysWithFallback_existInBundleDomains() throws IOException {
        ResourceBundleManager.setLocale(Locale.ROOT);
        assertKeysExist(collectKeys(FALLBACK_KEY_LOOKUP_PATTERN));
    }

    private void assertKeysExist(Map<ResourceBundleManager.BundleType, Set<String>> requiredKeysByBundleType) {
        for (Map.Entry<ResourceBundleManager.BundleType, Set<String>> entry : requiredKeysByBundleType.entrySet()) {
            ResourceBundle bundle = ResourceBundleManager.getBundle(entry.getKey());
            for (String key : entry.getValue()) {
                assertTrue("Missing required key '" + key + "' in bundle '" + entry.getKey().getBaseName() + "'",
                        bundle.containsKey(key));
            }
        }
    }

    @Test
    public void localizedBundles_areUsedWhenAvailable() {
        ResourceBundleManager.setLocale(Locale.GERMAN);
        assertEquals(":", ResourceBundleManager.getString(ResourceBundleManager.BundleType.DURATION_PICKER, "format.separator.time"));

        ResourceBundleManager.setLocale(Locale.CHINESE);
        String noNotifications = ResourceBundleManager.getString(ResourceBundleManager.BundleType.INFO_CENTER_VIEW, "placeholder.no-notifications");
        String showAll = ResourceBundleManager.getString(ResourceBundleManager.BundleType.INFO_CENTER_VIEW, "group.header.show.all");

        assertTrue(!"No notifications".equals(noNotifications) && !noNotifications.isBlank());
        assertTrue(!"Show All".equals(showAll) && !showAll.isBlank());
    }

    @Test
    public void format_usesLocaleSpecificLookupPattern() {
        ResourceBundleManager.setLocale(Locale.ENGLISH);
        assertEquals("Hello Duke", ResourceBundleManager.format("test-i18n", "hello.pattern", "Duke"));

        ResourceBundleManager.setLocale(Locale.FRENCH);
        assertEquals("Bonjour Duke", ResourceBundleManager.format("test-i18n", "hello.pattern", "Duke"));
    }

    @Test
    public void introductionBundlesContainAllKeysAndFormatProgress() throws IOException {
        Set<String> keys = Set.of("accessible.role-description", "back", "next", "finish", "skip", "progress");
        for (String language : List.of("ar", "da", "de", "en", "es", "fi", "fr", "it",
                "ja", "nl", "no", "pt", "sv", "uk", "zh")) {
            String path = "introduction-overlay_" + language + ".properties";
            Properties properties = new Properties();
            try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
                assertTrue("Missing bundle: " + path, stream != null);
                properties.load(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8));
            }
            assertEquals(path, keys, properties.stringPropertyNames());
            for (String key : keys) {
                assertTrue(path + ": empty " + key, !properties.getProperty(key).isBlank());
            }
            String progress = new MessageFormat(properties.getProperty("progress"), Locale.forLanguageTag(language))
                    .format(new Object[]{"1", "2"});
            assertTrue(path + ": " + progress, progress.contains("1") && progress.contains("2"));
        }
    }

    @Test
    public void contextHelpBundlesContainAllKeysAndFormatPageNumbers() throws IOException {
        Set<String> keys = Set.of("accessible.text.previous-page", "accessible.text.next-page",
                "accessible.text.page", "accessible.text.current-page");
        for (String language : List.of("ar", "da", "de", "en", "es", "fi", "fr", "it",
                "ja", "nl", "no", "pt", "sv", "uk", "zh")) {
            String path = "context-help-view_" + language + ".properties";
            Properties properties = new Properties();
            try (InputStream stream = getClass().getClassLoader().getResourceAsStream(path)) {
                assertTrue("Missing bundle: " + path, stream != null);
                properties.load(new java.io.InputStreamReader(stream, java.nio.charset.StandardCharsets.UTF_8));
            }
            assertEquals(path, keys, properties.stringPropertyNames());
            for (String key : keys) {
                assertTrue(path + ": empty " + key, !properties.getProperty(key).isBlank());
            }
            for (String key : List.of("accessible.text.page", "accessible.text.current-page")) {
                String formatted = new MessageFormat(properties.getProperty(key), Locale.forLanguageTag(language))
                        .format(new Object[]{"1", "2"});
                assertTrue(path + ": " + formatted, formatted.contains("1") && formatted.contains("2"));
            }
        }
    }

    private Map<ResourceBundleManager.BundleType, Set<String>> collectKeys(Pattern pattern) throws IOException {
        Map<ResourceBundleManager.BundleType, Set<String>> required = new TreeMap<>();
        Path sourceRoot = resolveSourceRoot();

        try (Stream<Path> stream = Files.walk(sourceRoot)) {
            stream.filter(path -> path.toString().endsWith(".java")).forEach(path -> {
                try {
                    String source = Files.readString(path);
                    Matcher matcher = pattern.matcher(source);
                    while (matcher.find()) {
                        ResourceBundleManager.BundleType bundleType = ResourceBundleManager.BundleType.valueOf(matcher.group(1));
                        String key = matcher.group(2);
                        required.computeIfAbsent(bundleType, ignored -> new TreeSet<>()).add(key);
                    }
                } catch (IOException ex) {
                    throw new RuntimeException("Failed to read source file: " + path, ex);
                }
            });
        }

        return required;
    }

    private Path resolveSourceRoot() {
        Path modulePath = Path.of("src/main/java/com/dlsc/gemsfx");
        if (Files.exists(modulePath)) {
            return modulePath;
        }

        Path repositoryPath = Path.of("gemsfx/src/main/java/com/dlsc/gemsfx");
        if (Files.exists(repositoryPath)) {
            return repositoryPath;
        }

        throw new IllegalStateException("Could not resolve source root for i18n key validation tests.");
    }
}
