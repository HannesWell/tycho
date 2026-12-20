/*******************************************************************************
 * Copyright (c) 2014, 2021 Bachmann electronic and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Bachmann electronic - initial API and implementation
 *******************************************************************************/
package org.eclipse.tycho.core.osgitools;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Properties;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.LegacySupport;
import org.apache.maven.project.MavenProject;
import org.apache.maven.settings.Settings;
import org.eclipse.tycho.ReactorProject;
import org.eclipse.tycho.helper.LegacyMavenSessionScope;
import org.eclipse.tycho.testing.TestUtil;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class BuildPropertiesParserImplTest {

    private BuildPropertiesParserImpl parser;
    private LegacySupport legacySupport;
    private MavenSession mavenSession;
    private MavenProject project1;
    private MavenProject project2;

    @BeforeEach
    public void setup() throws IllegalArgumentException, IllegalAccessException {
        legacySupport = mock(LegacySupport.class);
        mavenSession = mock(MavenSession.class);
        project1 = mock(MavenProject.class);
        project2 = mock(MavenProject.class);

        when(legacySupport.getSession()).thenReturn(mavenSession);
        when(mavenSession.getProjects()).thenReturn(Arrays.asList(project1, project2));

        when(project1.getBasedir()).thenReturn(new File("/bathToProject1"));
        when(project2.getBasedir()).thenReturn(new File("/bathToProject2"));

        parser = new BuildPropertiesParserImpl();
        parser.sessionScope = new LegacyMavenSessionScope(legacySupport);
    }

    @Test
    public void testInterpolateUsingReactorProjectSession(@TempDir Path directory) throws IOException {
        Files.writeString(directory.resolve("build.properties"), "jre.compilation.profile=${profile.name}\n");
        ReactorProject reactorProject = mock(ReactorProject.class);
        Properties userProperties = new Properties();
        userProperties.setProperty("profile.name", "JavaSE-17");
        when(reactorProject.getBasedir()).thenReturn(directory.toFile());
        when(reactorProject.adapt(MavenProject.class)).thenReturn(project1);
        when(reactorProject.adapt(MavenSession.class)).thenReturn(mavenSession);
        when(project1.getBasedir()).thenReturn(directory.toFile());
        when(project1.getProperties()).thenReturn(new Properties());
        when(mavenSession.getUserProperties()).thenReturn(userProperties);
        when(mavenSession.getSystemProperties()).thenReturn(new Properties());
        when(mavenSession.getSettings()).thenReturn(new Settings());

        Assertions.assertEquals("JavaSE-17", parser.parse(reactorProject).getJreCompilationProfile());
        verify(legacySupport, never()).getSession();
    }

    @Test
    public void testReadPropertiesFileWithExistingFile() throws IOException {
        File baseDir = TestUtil.getBasedir("buildproperties");
        Properties properties = BuildPropertiesParserImpl.readProperties(new File(baseDir, "build.properties"), null);
        Assertions.assertEquals(3, properties.size());
    }

    @Test
    public void testReadPropertiesWithNonExistingFile() {
        Properties properties = BuildPropertiesParserImpl.readProperties(new File("MISSING_FILE"), null);
        Assertions.assertEquals(0, properties.size());
    }

    @Test
    public void testInterpolateWithEmptyProperties() {
        parser.interpolate(new Properties(), null);
    }

}
