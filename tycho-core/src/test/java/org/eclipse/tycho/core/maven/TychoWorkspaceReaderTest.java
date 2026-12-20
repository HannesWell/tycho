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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;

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

    private static final DefaultArtifact ARTIFACT = new DefaultArtifact(
            TychoConstants.P2_GROUPID_PREFIX + "osgi.bundle", "example", "", "jar", "1.0");

    @Test
    void findsCachedArtifactUsingInjectedSession(@TempDir Path repository) throws Exception {
        Path artifact = createCachedArtifact(repository);
        MavenSession session = sessionWithRepository(repository);
        var reader = new TychoWorkspaceReader(new LegacyMavenSessionScope(mock(LegacySupport.class)), () -> session);

        assertEquals(artifact.toFile(), reader.findArtifact(ARTIFACT));
    }

    @Test
    void preservesThreadSessionOverride(@TempDir Path repository) throws Exception {
        Path artifact = createCachedArtifact(repository);
        var reader = readerWithThreadSession(repository);

        assertEquals(artifact.toFile(), reader.findArtifact(ARTIFACT));
    }

    @Test
    void missingArtifactWithoutCurrentProjectIsAWorkspaceMiss(@TempDir Path repository) {
        assertNull(readerWithThreadSession(repository).findArtifact(ARTIFACT));
    }

    private static Path createCachedArtifact(Path repository) throws Exception {
        Path artifact = repository.resolve("p2/osgi/bundle/example/1.0/example-1.0.jar");
        Files.createDirectories(artifact.getParent());
        return Files.createFile(artifact);
    }

    private static MavenSession sessionWithRepository(Path repository) {
        RepositorySystemSession repositorySession = mock(RepositorySystemSession.class);
        when(repositorySession.getLocalRepository()).thenReturn(new LocalRepository(repository.toFile()));
        MavenSession session = mock(MavenSession.class);
        when(session.getRepositorySession()).thenReturn(repositorySession);
        return session;
    }

    private static TychoWorkspaceReader readerWithThreadSession(Path repository) {
        LegacySupport legacySupport = mock(LegacySupport.class);
        MavenSession threadSession = sessionWithRepository(repository);
        when(legacySupport.getSession()).thenReturn(threadSession);
        return new TychoWorkspaceReader(new LegacyMavenSessionScope(legacySupport), () -> {
            throw new AssertionError("Session provider should not be called");
        });
    }
}
