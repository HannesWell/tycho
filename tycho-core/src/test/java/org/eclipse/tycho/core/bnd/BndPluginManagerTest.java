/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.core.bnd;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import java.util.Properties;

import org.apache.maven.execution.MavenSession;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.repository.MirrorSelector;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.tycho.bndlib.MavenCentralUrl;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import aQute.bnd.build.Workspace;
import aQute.bnd.service.RepositoryPlugin;

class BndPluginManagerTest {
    @Mock
    Map<String, RepositoryPlugin> repositoryPlugins;

    @InjectMocks
    BndPluginManager manager;

    @Test
    void usesMirrorFromProvidedSession() throws Exception {
        try (AutoCloseable mocks = MockitoAnnotations.openMocks(this)) {
            Workspace workspace = mock(Workspace.class);
            MavenSession session = mock(MavenSession.class);
            RepositorySystemSession repositorySession = mock(RepositorySystemSession.class);
            MirrorSelector mirrors = mock(MirrorSelector.class);
            when(workspace.getProperties()).thenReturn(new Properties());
            when(session.getUserProperties()).thenReturn(new Properties());
            when(session.getRepositorySession()).thenReturn(repositorySession);
            when(repositorySession.getMirrorSelector()).thenReturn(mirrors);
            when(mirrors.getMirror(any(RemoteRepository.class)))
                    .thenReturn(new RemoteRepository.Builder("mirror", "default", "https://example.org/maven").build());

            manager.setupWorkspace(workspace, session);

            verify(workspace).setProperty(MavenCentralUrl.PROPERTY, "https://example.org/maven");
        }
    }

    @Test
    void respectsExplicitCentralUrl() throws Exception {
        try (AutoCloseable mocks = MockitoAnnotations.openMocks(this)) {
            Workspace workspace = mock(Workspace.class);
            MavenSession session = mock(MavenSession.class);
            Properties properties = new Properties();
            properties.setProperty(MavenCentralUrl.PROPERTY, "https://example.org/explicit");
            when(session.getUserProperties()).thenReturn(properties);

            manager.setupWorkspace(workspace, session);

            verify(workspace, never()).setProperty(eq(MavenCentralUrl.PROPERTY), any());
        }
    }
}
