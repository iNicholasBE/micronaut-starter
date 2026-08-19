/*
 * Copyright 2017-2023 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.starter.feature.jobrunr;

import io.micronaut.context.annotation.Requires;
import io.micronaut.core.util.StringUtils;
import io.micronaut.starter.application.ApplicationType;
import io.micronaut.starter.application.generator.GeneratorContext;
import io.micronaut.starter.build.dependencies.Coordinate;
import io.micronaut.starter.build.dependencies.CoordinateResolver;
import io.micronaut.starter.build.dependencies.Dependency;
import io.micronaut.starter.build.dependencies.MicronautDependencyUtils;
import io.micronaut.starter.feature.Category;
import io.micronaut.starter.feature.MicronautCommunityFeature;
import io.micronaut.starter.feature.json.JsonFeature;
import io.micronaut.starter.options.MicronautVersion;
import io.micronaut.starter.util.VersionInfo;
import jakarta.inject.Singleton;
import org.jspecify.annotations.Nullable;

@Requires(property = "micronaut.starter.feature.jobrunr.jobrunr.enabled", value = StringUtils.TRUE, defaultValue = StringUtils.TRUE)
@Singleton
public class JobRunrFeature implements MicronautCommunityFeature {
    private static final String GROUP_ID_JOBRUNR = "org.jobrunr";
    private static final String JOBRUNR_ARTIFACT_ID = "jobrunr-micronaut-feature";
    private static final String JOBRUNR_ANNOTATIONS_ARTIFACT_ID = "jobrunr-micronaut-annotations";

    private static final String GROUP_ID_MICRONAUT = "io.micronaut";
    private static final String ARTIFACT_ID_MICRONAUT_INJECT = "micronaut-inject";
    private static final String ARTIFACT_ID_MICRONAUT_INJECT_JAVA = "micronaut-inject-java";
    private static final String ARTIFACT_ID_MICRONAUT_MANAGEMENT = "micronaut-management";

    private static final Dependency JOBRUNR_DEPENDENCY = Dependency.builder()
            .lookupArtifactId(JOBRUNR_ARTIFACT_ID)
            .compile()
            .build();

    /**
     * JobRunr's health indicator needs Micronaut Management, which JobRunr declares as a runtime
     * dependency. It is requested at compile scope here because a Maven Groovy project fails to
     * generate its Groovy stubs when Micronaut Management is only on the runtime classpath.
     */
    private static final Dependency MICRONAUT_MANAGEMENT_DEPENDENCY = MicronautDependencyUtils.coreDependency()
            .artifactId(ARTIFACT_ID_MICRONAUT_MANAGEMENT)
            .compile()
            .build();

    private static final String PROPERTY_JOBRUNR_BACKGROUND_JOB_SERVER_ENABLED = "jobrunr.background-job-server.enabled";
    private static final String PROPERTY_JOBRUNR_DASHBOARD_ENABLED = "jobrunr.dashboard.enabled";
    private static final String PROPERTY_JOBRUNR_DATABASE_TYPE = "jobrunr.database.type";
    private static final String VALUE_JOBRUNR_DATABASE_TYPE_IN_MEMORY = "mem";

    private final Dependency jobRunrAnnotationsDependency;

    public JobRunrFeature(CoordinateResolver coordinateResolver) {
        this.jobRunrAnnotationsDependency = Dependency.builder()
                .groupId(GROUP_ID_JOBRUNR)
                .artifactId(JOBRUNR_ANNOTATIONS_ARTIFACT_ID)
                .version(coordinateResolver.resolve(JOBRUNR_ANNOTATIONS_ARTIFACT_ID)
                        .map(Coordinate::getVersion)
                        .orElseThrow())
                .exclude(Dependency.builder()
                        .groupId(GROUP_ID_MICRONAUT)
                        .artifactId(ARTIFACT_ID_MICRONAUT_INJECT)
                        .build())
                .exclude(Dependency.builder()
                        .groupId(GROUP_ID_MICRONAUT)
                        .artifactId(ARTIFACT_ID_MICRONAUT_INJECT_JAVA)
                        .build())
                .annotationProcessor()
                .build();
    }

    @Override
    public MicronautVersion builtWithMicronautVersion() {
        return MicronautVersion.FOUR;
    }

    /**
     * {@code jobrunr-micronaut-feature} is compiled against Micronaut Framework 4, but it is binary
     * compatible with, and verified against, Micronaut Framework 5.
     *
     * @return whether JobRunr supports the Micronaut Framework version this starter generates for.
     */
    @Override
    public boolean supportsCurrentMicronautVersion() {
        return VersionInfo.getMicronautMajorVersion()
                .filter(major -> major == MicronautVersion.FOUR.getMajor() || major == MicronautVersion.FIVE.getMajor())
                .isPresent();
    }

    @Override
    public String getCommunityFeatureTitle() {
        return "JobRunr Integration for Micronaut";
    }

    @Override
    public String getCommunityFeatureName() {
        return "jobrunr";
    }

    @Override
    public String getCommunityContributor() {
        return "JobRunr";
    }

    @Override
    @Nullable
    public String getDescription() {
        return "Micronaut integration for JobRunr background processing in Java";
    }

    @Override
    public boolean supports(ApplicationType applicationType) {
        return true;
    }

    @Override
    public String getCategory() {
        return Category.SCHEDULING;
    }

    @Override
    public void apply(GeneratorContext generatorContext) {
        addDependencies(generatorContext);
        addConfiguration(generatorContext);
    }

    protected void addDependencies(GeneratorContext generatorContext) {
        generatorContext.addDependency(JOBRUNR_DEPENDENCY);
        generatorContext.addDependency(MICRONAUT_MANAGEMENT_DEPENDENCY);

        // Generates the Micronaut bean metadata JobRunr needs to discover methods annotated with
        // @Recurring at compile time. Without it, recurring jobs are never registered.
        // JobRunr publishes this artifact against Micronaut Framework 4, so its transitive Micronaut
        // dependencies are excluded. Languages without an annotation processor path resolve the
        // processor on the compilation classpath, where those artifacts clash with Micronaut Framework 5.
        generatorContext.addDependency(jobRunrAnnotationsDependency);

        // JobRunr resolves its own JsonMapper by scanning the classpath for a JSON library. Micronaut
        // Serialization alone does not satisfy it and the application context then fails to start.
        generatorContext.addDependency(JsonFeature.DEPENDENCY_MICRONAUT_JACKSON_DATABIND);
    }

    protected void addConfiguration(GeneratorContext generatorContext) {
        generatorContext.getConfiguration().put(PROPERTY_JOBRUNR_DATABASE_TYPE, VALUE_JOBRUNR_DATABASE_TYPE_IN_MEMORY);
        generatorContext.getConfiguration().put(PROPERTY_JOBRUNR_BACKGROUND_JOB_SERVER_ENABLED, true);
        generatorContext.getConfiguration().put(PROPERTY_JOBRUNR_DASHBOARD_ENABLED, true);
    }

    @Override
    public String getThirdPartyDocumentation() {
        return "https://www.jobrunr.io/en/documentation/configuration/micronaut/";
    }
}
