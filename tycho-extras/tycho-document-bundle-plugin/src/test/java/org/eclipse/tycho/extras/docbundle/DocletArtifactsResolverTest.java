/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.extras.docbundle;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.model.Dependency;
import org.apache.maven.project.MavenProject;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.resolution.DependencyRequest;
import org.eclipse.aether.resolution.DependencyResult;
import org.junit.jupiter.api.Test;

class DocletArtifactsResolverTest {

    @Test
    void resolvesUsingProvidedSession() throws Exception {
        RepositorySystem repositorySystem = mock(RepositorySystem.class);
        RepositorySystemSession repositorySession = mock(RepositorySystemSession.class);
        MavenSession session = mock(MavenSession.class);
        MavenProject project = mock(MavenProject.class);
        when(session.getCurrentProject()).thenReturn(project);
        when(session.getRepositorySession()).thenReturn(repositorySession);
        when(project.getPluginArtifactRepositories()).thenReturn(List.of());
        when(repositorySystem.resolveDependencies(eq(repositorySession), any(DependencyRequest.class)))
                .thenReturn(new DependencyResult(new DependencyRequest()));
        Dependency dependency = new Dependency();
        dependency.setGroupId("example");
        dependency.setArtifactId("doclet");
        dependency.setVersion("1");

        assertTrue(new DocletArtifactsResolver(repositorySystem).resolveArtifacts(List.of(dependency), session).isEmpty());

        verify(repositorySystem).resolveDependencies(eq(repositorySession), any(DependencyRequest.class));
    }

    @Test
    void emptyDependenciesDoNotRequireSession() throws Exception {
        RepositorySystem repositorySystem = mock(RepositorySystem.class);
        DocletArtifactsResolver resolver = new DocletArtifactsResolver(repositorySystem);
        assertTrue(resolver.resolveArtifacts(null, null).isEmpty());
        assertTrue(resolver.resolveArtifacts(List.of(), null).isEmpty());
    }
}
