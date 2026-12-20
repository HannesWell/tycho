/*******************************************************************************
 * Copyright (c) 2018, 2020 SAP SE and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     SAP SE - initial API and implementation
 *******************************************************************************/
package org.eclipse.tycho.compiler.jdt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.lang.reflect.Field;
import java.util.Enumeration;
import java.util.List;

import javax.inject.Provider;

import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.handler.DefaultArtifactHandler;
import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.DefaultMavenExecutionResult;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.model.Dependency;
import org.apache.maven.plugin.testing.SilentLog;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.tycho.core.maven.MavenDependenciesResolver;
import org.eclipse.tycho.compiler.jdt.copied.LibraryInfo;
import org.junit.jupiter.api.Test;

public class JdkLibraryInfoProviderTest {

    @Test
    @SuppressWarnings("deprecation")
    public void resolvesDetectorWithCurrentSession() throws Exception {
        MavenProject project = new MavenProject();
        MavenSession session = new MavenSession(null, (RepositorySystemSession) null,
                new DefaultMavenExecutionRequest(), new DefaultMavenExecutionResult());
        session.setProjects(List.of(project));
        File detector = new File("../tycho-lib-detector/target/classes/");
        DefaultJdkLibraryInfoProvider provider = new DefaultJdkLibraryInfoProvider();
        setField(provider, "mavenSessionProvider", (Provider<MavenSession>) () -> session);
        setField(provider, "dependenciesResolver", new MavenDependenciesResolver() {
            @Override
            public Artifact resolveArtifact(MavenProject currentProject, MavenSession currentSession,
                    Dependency dependency) {
                assertSame(project, currentProject);
                assertSame(session, currentSession);
                assertEquals("tycho-lib-detector", dependency.getArtifactId());
                Artifact artifact = new DefaultArtifact(dependency.getGroupId(), dependency.getArtifactId(),
                        dependency.getVersion(), "compile", "jar", null, new DefaultArtifactHandler("jar"));
                artifact.setFile(detector);
                return artifact;
            }
        });

        assertSame(detector, provider.getLibDetectorJar());
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    @Test
    public void testGetLibraryInfoForCurrentlyRunningJDK() throws Exception {
        JdkLibraryInfoProviderStub libInfoProvider = new JdkLibraryInfoProviderStub(
                new File("../tycho-lib-detector/target/classes/"), new SilentLog());
        String javaHome = System.getProperty("java.home");
        LibraryInfo libraryInfo = libInfoProvider.getLibraryInfo(javaHome);

        assertEquals(System.getProperty("java.version"), libraryInfo.getVersion());
        String expectedBootclasspath = getExpectedBootclasspath(javaHome);
        assertEquals(expectedBootclasspath, String.join(File.pathSeparator, libraryInfo.getBootpath()));
        String javaExtDirs = System.getProperty("java.ext.dirs");
        if (javaExtDirs != null) {
            assertEquals(javaExtDirs, String.join(File.pathSeparator, libraryInfo.getExtensionDirs()));
        }
        String javaEndorsedDirs = System.getProperty("java.endorsed.dirs");
        if (javaExtDirs != null) {
            assertEquals(javaEndorsedDirs, String.join(File.pathSeparator, libraryInfo.getEndorsedDirs()));
        }
    }

    @Test
    public void testGetLibraryInfoForFakeJDKWithoutJavaExecutable() throws Exception {
        JdkLibraryInfoProviderStub libInfoProvider = new JdkLibraryInfoProviderStub(
                new File("../tycho-lib-detector/target/classes/"), new SilentLog());
        LibraryInfo libInfo = libInfoProvider
                .getLibraryInfo(new File("src/test/resources/testJavaHome").getAbsolutePath());
        assertEquals("unknown", libInfo.getVersion());
        String[] bootpath = libInfo.getBootpath();
        assertEquals(2, bootpath.length);
        assertTrue(bootpath[0].endsWith("lib" + File.separator + "some.jar"));
        assertTrue(bootpath[1].endsWith("lib" + File.separator + "ext" + File.separator + "another.jar"));
        assertArrayEquals(new String[0], libInfo.getEndorsedDirs());
        assertArrayEquals(new String[0], libInfo.getExtensionDirs());
    }

    private String getExpectedBootclasspath(String javaHome) {
        String propertyKey = null;
        Enumeration<Object> keys = System.getProperties().keys();
        while (keys.hasMoreElements()) {
            String key = (String) keys.nextElement();
            if (key.endsWith(".boot.class.path")) { //$NON-NLS-1$
                propertyKey = key;
                break;
            }
        }
        if (propertyKey != null) {
            // Java version <= 8
            return System.getProperty(propertyKey);
        } else {
            // Java version >= 9
            File jrtFsJar = new File(javaHome, "lib/jrt-fs.jar");
            if (jrtFsJar.isFile()) {
                return jrtFsJar.getAbsolutePath();
            } else {
                return new File(javaHome, "jrt-fs.jar").getAbsolutePath();
            }
        }
    }
}
