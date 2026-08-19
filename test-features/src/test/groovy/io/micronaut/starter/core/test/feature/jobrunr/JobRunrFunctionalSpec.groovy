package io.micronaut.starter.core.test.feature.jobrunr

import io.micronaut.starter.io.ConsoleOutput
import io.micronaut.starter.io.FileSystemOutputHandler
import io.micronaut.starter.options.BuildTool
import io.micronaut.starter.options.Language
import io.micronaut.starter.template.RockerWritable
import io.micronaut.starter.test.BuildToolTest
import io.micronaut.starter.test.CommandSpec
import io.micronaut.starter.test.LanguageBuildCombinations
import io.micronaut.starter.util.LanguageUtils
import org.gradle.testkit.runner.BuildResult
import spock.lang.IgnoreIf

/**
 * Verifies that a project generated with the JobRunr community feature compiles and that its
 * application context starts. Starting the context exercises the whole feature: JobRunr needs a
 * StorageProvider, a JsonMapper and the annotation processor that registers {@code @Recurring}
 * methods, and it fails fast at startup when any of them is missing.
 */
class JobRunrFunctionalSpec extends CommandSpec {

    private static final String FEATURE_JOBRUNR = 'jobrunr-jobrunr'

    @Override
    String getTempDirectoryPrefix() {
        return 'jobrunr'
    }

    void "test #buildTool jobrunr with #language"(BuildTool buildTool, Language language) {
        when:
        generateProject(language, buildTool, [FEATURE_JOBRUNR])

        and:
        createTemplate(language)

        and:
        BuildResult result = executeGradle('test')

        then: 'the generated project compiles and its application context starts with JobRunr configured'
        result?.output?.contains('BUILD SUCCESS')

        where:
        [language, buildTool] << LanguageBuildCombinations.gradleCombinations()
    }

    @IgnoreIf({ BuildToolTest.IGNORE_MAVEN })
    void "test maven jobrunr with #language"(Language language) {
        when:
        generateProject(language, BuildTool.MAVEN, [FEATURE_JOBRUNR])

        and:
        createTemplate(language)

        and:
        String output = executeMaven('test')

        then:
        output?.contains('BUILD SUCCESS')

        where:
        language << LanguageUtils.supportedLanguages(BuildTool.MAVEN)
    }

    private void createTemplate(Language language) {
        def fsoh = new FileSystemOutputHandler(dir, ConsoleOutput.NOOP)
        fsoh.write(
                "src/main/${language.name}/example/micronaut/EmailService.${language.extension}",
                new RockerWritable(Class.forName("io.micronaut.starter.core.test.feature.jobrunr.emailservice${language.name}").template())
        )
    }
}
