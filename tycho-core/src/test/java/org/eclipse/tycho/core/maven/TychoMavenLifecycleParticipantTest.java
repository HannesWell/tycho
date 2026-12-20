/*******************************************************************************
 * Copyright (c) 2015 Bachmann electronic GmbH and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Bachmann electronic GmbH - initial API and implementation
 *******************************************************************************/
package org.eclipse.tycho.core.maven;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;

import org.apache.maven.MavenExecutionException;
import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.DefaultMavenExecutionResult;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.model.Build;
import org.apache.maven.model.Plugin;
import org.apache.maven.plugin.testing.SilentLog;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.tycho.resolver.TychoResolver;
import org.junit.jupiter.api.Test;

public class TychoMavenLifecycleParticipantTest {

    @Test
    @SuppressWarnings("deprecation")
    public void resolveProjectsUsesSharedSessionForEachParallelProject() throws Exception {
        DefaultMavenExecutionRequest request = new DefaultMavenExecutionRequest();
        request.setDegreeOfConcurrency(2);
        MavenSession session = new MavenSession(null, (RepositorySystemSession) null, request,
                new DefaultMavenExecutionResult());
        MavenProject first = createProject();
        MavenProject second = createProject();
        session.setProjects(List.of(first, second));
        TychoResolver resolver = mock(TychoResolver.class);
        CyclicBarrier barrier = new CyclicBarrier(2);
        doAnswer(invocation -> {
            assertSame(session, invocation.getArgument(0));
            MavenProject project = invocation.getArgument(1);
            assertSame(project, session.getCurrentProject());
            barrier.await(10, TimeUnit.SECONDS);
            assertSame(project, session.getCurrentProject());
            return null;
        }).when(resolver).resolveProject(any(), any());
        TychoMavenLifecycleParticipant participant = new TychoMavenLifecycleParticipant(new SilentLog());
        Field field = TychoMavenLifecycleParticipant.class.getDeclaredField("resolver");
        field.setAccessible(true);
        field.set(participant, resolver);

        participant.resolveProjects(session, List.of(first, second));

        verify(resolver, times(2)).resolveProject(any(), any());
        assertSame(first, session.getCurrentProject());
    }

    @Test
    @SuppressWarnings("deprecation")
    public void resolveProjectsRestoresCurrentProjectOnFailure() throws Exception {
        DefaultMavenExecutionRequest request = new DefaultMavenExecutionRequest();
        request.setDegreeOfConcurrency(1);
        MavenSession session = new MavenSession(null, (RepositorySystemSession) null, request,
                new DefaultMavenExecutionResult());
        MavenProject previous = createProject();
        MavenProject project = createProject();
        session.setProjects(List.of(previous, project));
        TychoResolver resolver = mock(TychoResolver.class);
        doAnswer(invocation -> {
            assertSame(project, session.getCurrentProject());
            throw new IllegalStateException("resolution failed");
        }).when(resolver).resolveProject(any(), any());
        TychoMavenLifecycleParticipant participant = new TychoMavenLifecycleParticipant(new SilentLog());
        Field field = TychoMavenLifecycleParticipant.class.getDeclaredField("resolver");
        field.setAccessible(true);
        field.set(participant, resolver);

        assertThrows(IllegalStateException.class, () -> participant.resolveProjects(session, List.of(project)));

        assertSame(previous, session.getCurrentProject());
    }

    @Test
    public void validateConsistentTychoVersionWithSameVersion() throws MavenExecutionException {
        TychoMavenLifecycleParticipant tycho = new TychoMavenLifecycleParticipant(new SilentLog());
        MavenProject project = createProject();
        addTychoPlugin(project, "tycho-packaging-plugin", "0.22.0");
        addTychoPlugin(project, "tycho-versions-plugin", "0.22.0");

        tycho.validateConsistentTychoVersion(Arrays.asList(project));
    }

    @Test
    public void validateConsistentTychoVersionWithNullAsVersion() throws MavenExecutionException {
        TychoMavenLifecycleParticipant tycho = new TychoMavenLifecycleParticipant(new SilentLog());
        MavenProject project = createProject();
        addTychoPlugin(project, "tycho-packaging-plugin", null);
        addTychoPlugin(project, "tycho-versions-plugin", "0.23.0");

        tycho.validateConsistentTychoVersion(Arrays.asList(project));
    }

    @Test
    public void validateConsistentTychoVersionWithDifferentVersionsInSameProject() throws MavenExecutionException {
        TychoMavenLifecycleParticipant tycho = new TychoMavenLifecycleParticipant(new SilentLog());
        MavenProject project = createProject();
        addTychoPlugin(project, "tycho-packaging-plugin", "0.22.0");
        addTychoPlugin(project, "tycho-versions-plugin", "0.23.0");

        assertThrows(MavenExecutionException.class,
                () -> tycho.validateConsistentTychoVersion(Arrays.asList(project)));
    }

    @Test
    public void validateConsistentTychoVersionWithDifferentVersionsInDifferentProjects() throws MavenExecutionException {
        TychoMavenLifecycleParticipant tycho = new TychoMavenLifecycleParticipant(new SilentLog());
        MavenProject project1 = createProject();
        addTychoPlugin(project1, "tycho-packaging-plugin", "0.22.0");
        MavenProject project2 = createProject();
        addTychoPlugin(project2, "tycho-versions-plugin", "0.23.0");

        assertThrows(MavenExecutionException.class,
                () -> tycho.validateConsistentTychoVersion(Arrays.asList(project1, project2)));
    }

    private MavenProject createProject() {
        MavenProject project = new MavenProject();
        project.setBuild(new Build());
        return project;
    }

    private void addTychoPlugin(MavenProject project, String artifactId, String version) {
        Plugin plugin = new Plugin();
        plugin.setGroupId("org.eclipse.tycho");
        plugin.setArtifactId(artifactId);
        plugin.setVersion(version);
        project.getBuild().addPlugin(plugin);
    }

}
