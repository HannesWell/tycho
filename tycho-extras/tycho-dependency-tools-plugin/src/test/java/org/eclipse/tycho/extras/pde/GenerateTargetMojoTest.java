/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.extras.pde;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import org.apache.maven.execution.DefaultMavenExecutionRequest;
import org.apache.maven.execution.DefaultMavenExecutionResult;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.internal.DefaultLegacySupport;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.tycho.core.TychoProjectManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GenerateTargetMojoTest {

    @Test
    @SuppressWarnings("deprecation")
    void resolvesProjectsWithSharedSession(@TempDir Path tempDir) throws Exception {
        MavenProject first = new MavenProject();
        MavenProject second = new MavenProject();
        first.setArtifactId("first");
        second.setArtifactId("second");
        MavenSession session = new MavenSession(null, (RepositorySystemSession) null,
                new DefaultMavenExecutionRequest(), new DefaultMavenExecutionResult());
        session.setProjects(List.of(first, second));
        Set<MavenProject> resolved = ConcurrentHashMap.newKeySet();
        TychoProjectManager projectManager = mock(TychoProjectManager.class);
        DefaultLegacySupport legacySupport = new DefaultLegacySupport();
        when(projectManager.getDependencyArtifacts(any())).thenAnswer(invocation -> {
            MavenProject project = invocation.getArgument(0);
            assertSame(project, session.getCurrentProject());
            assertSame(session, legacySupport.getSession());
            resolved.add(project);
            return Optional.empty();
        });
        GenerateTargetMojo mojo = new GenerateTargetMojo();
        setField(mojo, "projectManager", projectManager);
        setField(mojo, "legacySupport", legacySupport);
        setField(mojo, "mavenSession", session);
        setField(mojo, "mavenProject", first);
        Path targetFile = tempDir.resolve("generated.target");
        setField(mojo, "targetFile", targetFile.toFile());

        legacySupport.setSession(session);
        try {
            FutureTask<Void> task = new FutureTask<>(() -> {
                mojo.execute();
                return null;
            });
            new Thread(task).start();
            task.get(30, TimeUnit.SECONDS);

            assertSame(session, legacySupport.getSession());
            assertEquals(Set.of(first, second), resolved);
            assertSame(first, session.getCurrentProject());
            assertTrue(Files.isRegularFile(targetFile));
        } finally {
            legacySupport.setSession(null);
        }
    }

    private static void setField(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
