/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which accompanies this distribution,
 * and is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.core.osgitools;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.apache.maven.execution.MavenSession;
import org.eclipse.tycho.ReactorProject;
import org.junit.jupiter.api.Test;

class AbstractTychoProjectTest {

    @Test
    void usesAdaptedSessionBeforeSessionScopedFallback() {
        AbstractTychoProject project = mock(AbstractTychoProject.class, CALLS_REAL_METHODS);
        ReactorProject reactorProject = mock(ReactorProject.class);
        MavenSession adaptedSession = mock(MavenSession.class);
        when(reactorProject.adapt(MavenSession.class)).thenReturn(adaptedSession);
        project.mavenSessionProvider = () -> {
            throw new AssertionError("Session provider should not be called");
        };

        assertSame(adaptedSession, project.getMavenSession(reactorProject));
    }

    @Test
    void usesSessionScopedFallbackWhenProjectHasNoSession() {
        AbstractTychoProject project = mock(AbstractTychoProject.class, CALLS_REAL_METHODS);
        ReactorProject reactorProject = mock(ReactorProject.class);
        MavenSession session = mock(MavenSession.class);
        project.mavenSessionProvider = () -> session;

        assertSame(session, project.getMavenSession(reactorProject));
    }
}
