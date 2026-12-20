/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation and others.
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which accompanies this distribution,
 * and is available at https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.tycho.helper;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Singleton;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.LegacySupport;

/**
 * Compatibility boundary for callbacks that may run without Maven thread context and for workers
 * that call Maven components which still read that context. Prefer an explicit session or a
 * session-scoped provider when the caller is already part of a Maven build.
 */
@Named
@Singleton
public class LegacyMavenSessionScope {

    private final LegacySupport legacySupport;

    @Inject
    public LegacyMavenSessionScope(LegacySupport legacySupport) {
        this.legacySupport = legacySupport;
    }

    /**
     * Returns the session on the calling thread, or {@code null} if none is installed.
     * Unlike an injected session provider, this also observes temporary legacy overrides.
     */
    public MavenSession currentSession() {
        return legacySupport.getSession();
    }

    /**
     * Exposes a session to Maven's legacy consumers until the scope is closed on the same thread.
     * Replacing a different session can invalidate copies of its context inherited by other threads.
     */
    public Scope enter(MavenSession session) {
        MavenSession previous = legacySupport.getSession();
        boolean changed = previous != session;
        if (changed) {
            // Maven clears the inherited legacy reference even when setting the same session.
            legacySupport.setSession(session);
        }
        return new Scope(previous, changed);
    }

    public final class Scope implements AutoCloseable {
        private final MavenSession previous;
        private final boolean changed;

        private Scope(MavenSession previous, boolean changed) {
            this.previous = previous;
            this.changed = changed;
        }

        @Override
        public void close() {
            if (changed) {
                legacySupport.setSession(previous);
            }
        }
    }
}
