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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.inject.Provider;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.LegacySupport;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.repository.LocalRepository;
import org.eclipse.tycho.TychoConstants;
import org.eclipse.tycho.helper.LegacyMavenSessionScope;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TychoWorkspaceReaderTest {

    @Test
    void findsCachedArtifactUsingInjectedSession(@TempDir Path repository) throws Exception {
        Path artifact = repository.resolve("p2/osgi/bundle/example/1.0/example-1.0.jar");
        Files.createDirectories(artifact.getParent());
        Files.createFile(artifact);
        RepositorySystemSession repositorySession = mock(RepositorySystemSession.class);
        when(repositorySession.getLocalRepository()).thenReturn(new LocalRepository(repository.toFile()));
        MavenSession session = mock(MavenSession.class);
        when(session.getRepositorySession()).thenReturn(repositorySession);
        TychoWorkspaceReader reader = new TychoWorkspaceReader();
        Field field = TychoWorkspaceReader.class.getDeclaredField("mavenSessionProvider");
        field.setAccessible(true);
        field.set(reader, (Provider<MavenSession>) () -> session);
        Field scopeField = TychoWorkspaceReader.class.getDeclaredField("sessionScope");
        scopeField.setAccessible(true);
        scopeField.set(reader, new LegacyMavenSessionScope(mock(LegacySupport.class)));

        assertEquals(artifact.toFile(),
                reader.findArtifact(new DefaultArtifact(TychoConstants.P2_GROUPID_PREFIX + "osgi.bundle", "example",
                        "", "jar", "1.0")));
    }

    @Test
    void preservesThreadSessionOverride(@TempDir Path repository) throws Exception {
        Path artifact = repository.resolve("p2/osgi/bundle/example/1.0/example-1.0.jar");
        Files.createDirectories(artifact.getParent());
        Files.createFile(artifact);
        RepositorySystemSession repositorySession = mock(RepositorySystemSession.class);
        when(repositorySession.getLocalRepository()).thenReturn(new LocalRepository(repository.toFile()));
        MavenSession session = mock(MavenSession.class);
        when(session.getRepositorySession()).thenReturn(repositorySession);
        LegacySupport legacySupport = mock(LegacySupport.class);
        when(legacySupport.getSession()).thenReturn(session);
        TychoWorkspaceReader reader = new TychoWorkspaceReader();
        Field field = TychoWorkspaceReader.class.getDeclaredField("mavenSessionProvider");
        field.setAccessible(true);
        field.set(reader, (Provider<MavenSession>) () -> {
            throw new AssertionError("Session provider should not be called");
        });
        Field scopeField = TychoWorkspaceReader.class.getDeclaredField("sessionScope");
        scopeField.setAccessible(true);
        scopeField.set(reader, new LegacyMavenSessionScope(legacySupport));

        assertEquals(artifact.toFile(),
                reader.findArtifact(new DefaultArtifact(TychoConstants.P2_GROUPID_PREFIX + "osgi.bundle", "example",
                        "", "jar", "1.0")));
    }
}
