/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which accompanies this distribution,
 * and is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.core.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import javax.inject.Inject;

import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.DefaultMavenExecutionResult;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.execution.MojoExecutionEvent;
import org.apache.maven.model.Plugin;
import org.apache.maven.plugin.MojoExecution;
import org.apache.maven.project.MavenProject;
import org.codehaus.plexus.testing.PlexusTest;
import org.codehaus.plexus.util.xml.Xpp3Dom;
import org.eclipse.tycho.helper.MojoExecutionHelper;
import org.eclipse.tycho.helper.PluginConfigurationHelper;
import org.junit.jupiter.api.Test;

@PlexusTest
class PluginConfigurationHelperTest {

    @Inject
    private PluginConfigurationHelper helper;

    @Test
    void interpolatesConfigurationForTheRequestedProject() {
        MavenProject currentProject = new MavenProject();
        currentProject.setArtifactId("current");
        MavenSession session = sessionFor(currentProject);
        MavenProject requestedProject = new MavenProject();
        requestedProject.setArtifactId("requested");
        Plugin plugin = new Plugin();
        plugin.setGroupId("example");
        plugin.setArtifactId("example-plugin");
        plugin.setConfiguration(configuration("${project.artifactId}"));
        requestedProject.getBuild().addPlugin(plugin);

        var configuration = helper.getConfiguration("example", "example-plugin", null, requestedProject, session);

        assertEquals("requested", configuration.getString("value").orElseThrow());
        assertSame(currentProject, session.getCurrentProject());
    }

    @Test
    void interpolatesMojoConfigurationUsingItsExecutionSession() throws Exception {
        MavenProject project = new MavenProject();
        MavenSession session = sessionFor(project);
        session.getUserProperties().setProperty("example", "from-event");
        MojoExecution execution = new MojoExecution(new Plugin(), "test", "test");
        execution.setConfiguration(configuration("${example}"));
        MojoExecutionEvent event = new MojoExecutionEvent(session, project, execution, null);
        MojoExecutionHelper listener = new MojoExecutionHelper();
        listener.beforeMojoExecution(event);
        try {
            assertEquals("from-event", helper.getConfiguration().getString("value").orElseThrow());
        } finally {
            listener.afterMojoExecutionSuccess(event);
        }
    }

    private static MavenSession sessionFor(MavenProject project) {
        MavenSession session = new MavenSession(null, null, new DefaultMavenExecutionRequest(),
                new DefaultMavenExecutionResult());
        session.setCurrentProject(project);
        return session;
    }

    private static Xpp3Dom configuration(String expression) {
        Xpp3Dom configuration = new Xpp3Dom("configuration");
        Xpp3Dom value = new Xpp3Dom("value");
        value.setValue(expression);
        configuration.addChild(value);
        return configuration;
    }
}
