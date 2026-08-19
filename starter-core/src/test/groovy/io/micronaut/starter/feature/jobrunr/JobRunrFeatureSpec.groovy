package io.micronaut.starter.feature.jobrunr

import io.micronaut.starter.ApplicationContextSpec
import io.micronaut.starter.BuildBuilder
import io.micronaut.starter.application.ApplicationType
import io.micronaut.starter.application.generator.GeneratorContext
import io.micronaut.starter.build.BuildTestUtil
import io.micronaut.starter.build.BuildTestVerifier
import io.micronaut.starter.build.dependencies.Scope
import io.micronaut.starter.feature.Category
import io.micronaut.starter.feature.Feature
import io.micronaut.starter.fixture.CommandOutputFixture
import io.micronaut.starter.options.BuildTool
import io.micronaut.starter.options.Language
import io.micronaut.starter.options.MicronautVersion
import io.micronaut.starter.util.VersionInfo
import spock.lang.Shared
import spock.lang.Subject

class JobRunrFeatureSpec extends ApplicationContextSpec implements CommandOutputFixture {

    private static final String GROUP_ID_JOBRUNR = 'org.jobrunr'
    private static final String ARTIFACT_ID_JOBRUNR_MICRONAUT_FEATURE = 'jobrunr-micronaut-feature'
    private static final String ARTIFACT_ID_JOBRUNR_MICRONAUT_ANNOTATIONS = 'jobrunr-micronaut-annotations'

    @Shared
    @Subject
    JobRunrFeature jobRunrFeature = beanContext.getBean(JobRunrFeature)

    void 'jobrunr feature is named jobrunr-jobrunr and has a title and description'() {
        expect:
        jobRunrFeature.name == 'jobrunr-jobrunr'
        jobRunrFeature.title == 'JobRunr JobRunr Integration for Micronaut'
        jobRunrFeature.description == 'Micronaut integration for JobRunr background processing in Java'
    }

    void 'test value of third party documentation'() {
        expect:
        jobRunrFeature.thirdPartyDocumentation == 'https://www.jobrunr.io/en/documentation/configuration/micronaut/'
    }

    void "JobRunr supports #description application type"(ApplicationType applicationType, String description) {
        expect:
        jobRunrFeature.supports(applicationType)

        where:
        applicationType << ApplicationType.values()
        description = applicationType.name
    }

    void "JobRunr is community feature"() {
        expect:
        jobRunrFeature.isCommunity()
    }

    void "JobRunr is in the scheduling category"() {
        expect:
        jobRunrFeature.category == Category.SCHEDULING
    }

    void "JobRunr is built with Micronaut Framework 4"() {
        expect:
        jobRunrFeature.builtWithMicronautVersion() == MicronautVersion.FOUR
    }

    void "JobRunr supports both Micronaut Framework 4 and 5"() {
        expect: 'the artifact is compiled against Micronaut Framework 4 but is binary compatible with Micronaut Framework 5'
        jobRunrFeature.supportsCurrentMicronautVersion()

        and: 'so the feature is offered for the Micronaut Framework version this starter generates for'
        jobRunrFeature.isVisible()

        and:
        VersionInfo.micronautMajorVersion.get() in [MicronautVersion.FOUR.major, MicronautVersion.FIVE.major]
    }

    void "JobRunr is selectable by name"() {
        when:
        Optional<Feature> feature = findFeatureByName(jobRunrFeature.name)

        then:
        feature.present
        feature.get() instanceof JobRunrFeature
    }

    void "test dependencies added for jobrunr feature for build tool #buildTool and language #language"(BuildTool buildTool, Language language) {
        when:
        String template = new BuildBuilder(beanContext, buildTool)
                .language(language)
                .features([jobRunrFeature.name])
                .render()
        BuildTestVerifier verifier = BuildTestUtil.verifier(buildTool, language, template)

        then: 'the JobRunr Micronaut integration is a compile dependency'
        verifier.hasDependency(GROUP_ID_JOBRUNR, ARTIFACT_ID_JOBRUNR_MICRONAUT_FEATURE, Scope.COMPILE)

        and: 'the annotation processor that registers @Recurring jobs is applied'
        verifier.hasAnnotationProcessor(GROUP_ID_JOBRUNR, ARTIFACT_ID_JOBRUNR_MICRONAUT_ANNOTATIONS)

        and: 'a JSON databind implementation is present, JobRunr fails to create its JsonMapper without one'
        verifier.hasDependency('io.micronaut', 'micronaut-jackson-databind', Scope.COMPILE)

        and: 'Micronaut Management is requested at compile scope for the JobRunr health indicator'
        verifier.hasDependency('io.micronaut', 'micronaut-management', Scope.COMPILE)

        where:
        [buildTool, language] << [BuildTool.values().toList(), Language.values().toList()]
                .combinations()
                .findAll { it -> supportedLanguages(it[0] as BuildTool).contains(it[1]) }
    }

    void "the jobrunr annotation processor uses the #language processor configuration for Gradle"(Language language, String configuration) {
        when:
        String template = new BuildBuilder(beanContext, BuildTool.GRADLE)
                .language(language)
                .features([jobRunrFeature.name])
                .render()

        then:
        template.contains(configuration + '("org.jobrunr:jobrunr-micronaut-annotations:')

        where:
        language        | configuration
        Language.JAVA   | 'annotationProcessor'
        Language.GROOVY | 'compileOnly'
    }

    void 'verify jobrunr configuration'() {
        when:
        GeneratorContext commandContext = buildGeneratorContext([jobRunrFeature.name])

        then: 'an in-memory StorageProvider is configured, without it the application context fails to start'
        commandContext.configuration.get('jobrunr.database.type') == 'mem'

        and: 'the background job server processes jobs out of the box'
        commandContext.configuration.get('jobrunr.background-job-server.enabled') == true

        and: 'the dashboard is available out of the box'
        commandContext.configuration.get('jobrunr.dashboard.enabled') == true
    }

    void 'jobrunr can be combined with a database feature'() {
        when:
        GeneratorContext commandContext = buildGeneratorContext([jobRunrFeature.name, 'data-jdbc', 'h2'])

        then:
        noExceptionThrown()
        commandContext.configuration.get('jobrunr.background-job-server.enabled') == true
    }

    void 'test readme.md with feature jobrunr contains a link to the JobRunr documentation'() {
        when:
        Map<String, String> output = generate([jobRunrFeature.name])
        String readme = output['README.md']

        then:
        readme
        readme.contains('https://www.jobrunr.io/en/documentation/configuration/micronaut/')
    }
}
