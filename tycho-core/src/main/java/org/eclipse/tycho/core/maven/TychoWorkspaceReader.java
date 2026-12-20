/*******************************************************************************
 * Copyright (c) 2022, 2025 Christoph Läubrich and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 *
 * Contributors:
 *    Christoph Läubrich - initial API and implementation
 *******************************************************************************/
package org.eclipse.tycho.core.maven;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

import javax.inject.Inject;
import javax.inject.Named;
import javax.inject.Provider;
import javax.inject.Singleton;

import org.apache.maven.execution.MavenSession;
import org.apache.maven.model.Model;
import org.apache.maven.model.io.ModelWriter;
import org.apache.maven.project.MavenProject;
import org.apache.maven.repository.internal.MavenWorkspaceReader;
import org.codehaus.plexus.logging.Logger;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.repository.LocalRepository;
import org.eclipse.aether.repository.WorkspaceRepository;
import org.eclipse.tycho.ArtifactDescriptor;
import org.eclipse.tycho.ArtifactKey;
import org.eclipse.tycho.DependencyArtifacts;
import org.eclipse.tycho.ReactorProject;
import org.eclipse.tycho.TychoConstants;
import org.eclipse.tycho.core.osgitools.DefaultReactorProject;
import org.eclipse.tycho.helper.LegacyMavenSessionScope;

@Named("TychoWorkspaceReader")
@Singleton
public class TychoWorkspaceReader implements MavenWorkspaceReader {
    private final WorkspaceRepository repository;

    private final LegacyMavenSessionScope sessionScope;
    private final Provider<MavenSession> mavenSessionProvider;

    @Inject
    private Logger logger;

    @Inject
    private ModelWriter modelWriter;

    @Inject
    public TychoWorkspaceReader(LegacyMavenSessionScope sessionScope, Provider<MavenSession> mavenSessionProvider) {
        this.sessionScope = sessionScope;
        this.mavenSessionProvider = mavenSessionProvider;
        repository = new WorkspaceRepository("tycho", null);
    }

    @Override
    public WorkspaceRepository getRepository() {
        return repository;
    }

    @Override
    public File findArtifact(final Artifact artifact) {
        final boolean isP2Artifact = artifact.getGroupId().startsWith(TychoConstants.P2_GROUPID_PREFIX);

        // TODO: Maven should actually call #findModel instead
        //  See https://issues.apache.org/jira/browse/MNG-7496
        if ("pom".equals(artifact.getExtension())) {
            if (isP2Artifact) {
                return findPomArtifact(artifact);
            }

            return null;
        }

        if (isP2Artifact) {
            return findP2Artifact(artifact);
        }

        // TODO: this is a "standard" Maven artifact, but we probably still know it from P2!
        //  It would be good to reuse the P2 item as it might be signed but that must be
        //  considered carefully as P2 items have a different location so we must relocate them.
        //  But if we do so, this might confuse standard Maven if it finds things not matching what is in central.
        //  What should work quite good is to first ask all remote repositories for the file and then fall back to P2.
        //  The main issue here is the 'pom=consider' that requires special filename mapping while Maven is happy with
        //  a different path as well. So another approach might be to adjust the 'pom=consider' to ignore dependencies
        //  added by tycho itself.
        return findMavenArtifact(artifact);
    }

    @Override
    public List<String> findVersions(final Artifact artifact) {
        return Collections.emptyList();
    }

    @Override
    public Model findModel(final Artifact artifact) {
        if (artifact.getGroupId().startsWith(TychoConstants.P2_GROUPID_PREFIX)) {
            logger.debug("Find the model for " + artifact);
            // TODO: due to a bug in Maven we can not use this here.
            //  See Tycho issue #1388
            //  See https://issues.apache.org/jira/browse/MNG-7544
            // return getP2Model(artifact);
        }

        return null;
    }

    private File findPomArtifact(final Artifact artifact) {
        logger.debug("Find the POM file for " + artifact);
        final File pomFile = getFileForArtifact(artifact, sessionScope.currentSession());

        if (pomFile.isFile()) {
            return pomFile;
        }

        pomFile.getParentFile().mkdirs();

        try {
            modelWriter.write(pomFile, new HashMap<>(), getP2Model(artifact));
            return pomFile;
        } catch (final IOException e) {
            logger.debug("Cannot write the POM model", e);
        }

        return null;
    }

    private File findP2Artifact(final Artifact artifact) {
        final MavenSession session = sessionScope.currentSession();
        // Attempt a fast lookup first
        final File cachedFile = getFileForArtifact(artifact, session);

        if (cachedFile.isFile()) {
            return cachedFile;
        }

        final MavenProject currentProject = session == null ? null : session.getCurrentProject();
        if (currentProject != null) {
            final ReactorProject reactorProject = DefaultReactorProject.adapt(currentProject);
            final DependencyArtifacts dependencyMetadata = (DependencyArtifacts) reactorProject
                    .getContextValue(TychoConstants.CTX_DEPENDENCY_ARTIFACTS);
            if (dependencyMetadata != null) {
                logger.debug("Attempting to resolve " + artifact + " for project " + currentProject);

                for (final ArtifactDescriptor descriptor : dependencyMetadata.getArtifacts()) {
                    if (isArtifactMatch(descriptor.getKey(), artifact)) {
                        return descriptor.getLocation(true);
                    }
                }
            }
        }

        return null;
    }

    private boolean isArtifactMatch(final ArtifactKey artifactKey, final Artifact artifact) {
        final String groupId = artifact.getGroupId();
        final String type = groupId.substring(TychoConstants.P2_GROUPID_PREFIX.length()).replace('.', '-');
        return artifactKey.getType().equals(type) && artifactKey.getId().equals(artifact.getArtifactId())
                && artifactKey.getVersion().equals(artifact.getVersion());
    }

    private File findMavenArtifact(final Artifact artifact) {
        // TODO: the implementation should be quite similar to #findP2Artifact.
        //  Inject and use P2ResolverFactory#resolveDependencyDescriptor(ArtifactDescriptor)
        //  to get the Maven groupId/artifactId/version information, which must then be
        //  compared to the inputted artifact information.
        //  The returned Maven information should also be validated.
        //  For that, see MavenDependencyInjector#isValidMavenDescriptor
        return null;
    }

    private File getFileForArtifact(final Artifact artifact, MavenSession session) {
        if (session == null) {
            session = mavenSessionProvider.get();
        }
        final RepositorySystemSession repositorySession = session.getRepositorySession();
        final LocalRepository localRepository = repositorySession.getLocalRepository();
        final File basedir = localRepository.getBasedir();
        final String repositoryPath = "p2/osgi/bundle/" + artifact.getArtifactId() + "/" + artifact.getVersion() + "/"
                + artifact.getArtifactId() + "-" + artifact.getVersion() + "." + artifact.getExtension();

        return new File(basedir, repositoryPath);
    }

    private Model getP2Model(final Artifact artifact) {
        final String groupId = artifact.getGroupId();
        final Model model = new Model();
        model.setModelVersion("4.0.0");
        model.setArtifactId(artifact.getArtifactId());
        model.setGroupId(groupId);
        model.setVersion(artifact.getVersion());
        model.setPackaging(artifact.getProperty("packaging", null));

        if (model.getPackaging() == null) {
            model.setPackaging(groupId.substring(TychoConstants.P2_GROUPID_PREFIX.length()).replace('.', '-'));
        }

        return model;
    }
}
