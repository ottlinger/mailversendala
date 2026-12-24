package de.aikiit.mailversendala;

/*
 * Copyright (c) P. Ottlinger
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */


import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Created by hirsch on 15.05.17.
 */
public class MailConfigTest {

    @TempDir
    Path directory;

    @Test
    void readsExternalUtf8ConfigurationAndAllowsJvmOverrides() throws Exception {
        Path file = directory.resolve("mail.properties");
        Files.writeString(file, "subject=Einladung für Jörg\nhtmltemplate=external.html\ndemomode=true\n"
                + "replyto=antwort@example.test\nto=myself@example.test\n");
        String previousConfig = System.getProperty("config");
        String previousSubject = System.getProperty("subject");
        try {
            System.setProperty("config", file.toString());
            System.clearProperty("subject");
            MailConfig external = new MailConfig();
            assertThat(external.getSubject()).isEqualTo("Einladung für Jörg");
            assertThat(external.getHtmlTemplate()).isEqualTo("external.html");
            assertThat(external.getReplyTo()).isEqualTo("antwort@example.test");
            assertThat(external.getTo()).isEqualTo("myself@example.test");
            assertThat(external.sendOutMails()).isFalse();
            assertThat(external.getPlaintextTemplate()).isEqualTo("mailtemplate.txt");

            System.setProperty("subject", "JVM override");
            assertThat(new MailConfig().getSubject()).isEqualTo("JVM override");
        } finally {
            restoreProperty("config", previousConfig);
            restoreProperty("subject", previousSubject);
        }
    }

    @Test
    void rejectsMissingBlankAndMalformedConfigurationInsteadOfUsingDefaults() throws Exception {
        String previousConfig = System.getProperty("config");
        Path malformed = directory.resolve("malformed.properties");
        Files.writeString(malformed, "password=secret\\uINVALID\n");
        try {
            for (String path : Arrays.asList(directory.resolve("missing.properties").toString(),
                    directory.toString(), " ", malformed.toString())) {
                System.setProperty("config", path);
                assertThatThrownBy(MailConfig::new)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageNotContaining("secret");
            }
        } finally {
            restoreProperty("config", previousConfig);
        }
    }

    private static void restoreProperty(String key, String previous) {
        if (previous == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, previous);
        }
    }

    @Test
    public void ensureConfigurationIsValid() {
        String previousBaseDir = System.getProperty("basedir");
        try {
            System.clearProperty("basedir");
            MailConfig mailConfig = new MailConfig();
            for (String token : Arrays.asList(mailConfig.getSubject(), mailConfig.getFrom(), mailConfig.getPassword(), mailConfig.getHost(), mailConfig.getTo(), mailConfig.getUsername(), mailConfig.getCsvPath(), mailConfig.getTemplatePath())) {
                assertThat(token).isNotNull();
            }

            assertThat(mailConfig.getPort()).isGreaterThan(0);
            assertThat(mailConfig.getBaseDir()).isEmpty();
            assertThat(mailConfig.getCsvPath()).isEqualTo("mailversendala-example.csv");
            assertThat(mailConfig.getTemplatePath()).isEqualTo("template");
            assertThat(mailConfig.getHtmlTemplate()).isEqualTo("mailtemplate.html");
            assertThat(mailConfig.getPlaintextTemplate()).isEqualTo("mailtemplate.txt");
            assertThat(mailConfig.getAttachments()).isEmpty();
            assertThat(mailConfig.getReplyTo()).isEmpty();
            assertThat(mailConfig.getTo()).isEmpty();
        } finally {
            restoreProperty("basedir", previousBaseDir);
        }
    }

    @Test
    void resolvesCsvAndTemplatePathsRelativeToBaseDir() throws Exception {
        Path base = directory.resolve("mailing-2026");
        Path file = directory.resolve("mail.properties");
        Files.writeString(file, "basedir=" + base.toString().replace("\\", "\\\\") + "\n"
                + "csvpath=test.csv\n");
        String previousConfig = System.getProperty("config");
        String previousBaseDir = System.getProperty("basedir");
        String previousCsvPath = System.getProperty("csvpath");
        String previousTemplatePath = System.getProperty("templatepath");
        try {
            System.setProperty("config", file.toString());
            System.clearProperty("basedir");
            System.clearProperty("csvpath");
            System.clearProperty("templatepath");

            MailConfig config = new MailConfig();
            assertThat(config.getBaseDir()).isEqualTo(base.normalize().toString());
            assertThat(config.getCsvPath()).isEqualTo(base.resolve("test.csv").normalize().toString());
            assertThat(config.getTemplatePath()).isEqualTo(base.normalize().toString());

            System.setProperty("templatepath", "templates");
            assertThat(new MailConfig().getTemplatePath())
                    .isEqualTo(base.resolve("templates").normalize().toString());

            Path absoluteCsv = directory.resolve("override.csv").toAbsolutePath();
            System.setProperty("csvpath", absoluteCsv.toString());
            assertThat(new MailConfig().getCsvPath()).isEqualTo(absoluteCsv.normalize().toString());

            System.setProperty("csvpath", "   ");
            assertThat(new MailConfig().getCsvPath()).isEmpty();

            Path overrideBase = directory.resolve("other-base");
            System.clearProperty("csvpath");
            System.clearProperty("templatepath");
            System.setProperty("basedir", overrideBase.toString());
            MailConfig overridden = new MailConfig();
            assertThat(overridden.getBaseDir()).isEqualTo(overrideBase.normalize().toString());
            assertThat(overridden.getCsvPath()).isEqualTo(overrideBase.resolve("test.csv").normalize().toString());
            assertThat(overridden.getTemplatePath()).isEqualTo(overrideBase.normalize().toString());
        } finally {
            restoreProperty("config", previousConfig);
            restoreProperty("basedir", previousBaseDir);
            restoreProperty("csvpath", previousCsvPath);
            restoreProperty("templatepath", previousTemplatePath);
        }
    }
}
