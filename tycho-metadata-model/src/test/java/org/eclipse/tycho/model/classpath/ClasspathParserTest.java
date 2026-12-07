/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.model.classpath;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ClasspathParserTest {

    @TempDir
    Path tempDir;

    @Test
    public void testIgnoreOptionalProblemsAttribute() throws Exception {
        File classpath = tempDir.resolve(".classpath").toFile();
        Files.writeString(classpath.toPath(), """
                <?xml version="1.0" encoding="UTF-8"?>
                <classpath>
                    <classpathentry kind="src" path="src">
                        <attributes>
                            <attribute name="ignore_optional_problems" value="true"/>
                        </attributes>
                    </classpathentry>
                    <classpathentry kind="src" path="other"/>
                </classpath>
                """);
        List<Boolean> flags = ClasspathParser.parse(classpath).stream()
                .filter(SourceFolderClasspathEntry.class::isInstance).map(SourceFolderClasspathEntry.class::cast)
                .map(SourceFolderClasspathEntry::isIgnoreOptionalProblems).toList();
        assertEquals(List.of(true, false), flags);
    }
}
