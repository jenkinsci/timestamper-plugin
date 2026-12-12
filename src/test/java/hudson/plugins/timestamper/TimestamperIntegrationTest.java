package hudson.plugins.timestamper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import hudson.Functions;
import hudson.model.FreeStyleBuild;
import hudson.model.FreeStyleProject;
import hudson.model.User;
import hudson.model.queue.QueueTaskFuture;
import hudson.tasks.BatchFile;
import hudson.tasks.Shell;
import java.io.BufferedReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import jenkins.model.experimentalflags.UserExperimentalFlagsProperty;
import org.htmlunit.ScriptResult;
import org.htmlunit.WebClientUtil;
import org.htmlunit.html.HtmlButton;
import org.htmlunit.html.HtmlElement;
import org.htmlunit.html.HtmlInput;
import org.htmlunit.html.HtmlPage;
import org.htmlunit.html.HtmlPreformattedText;
import org.htmlunit.html.HtmlSpan;
import org.jenkinsci.plugins.workflow.cps.CpsFlowDefinition;
import org.jenkinsci.plugins.workflow.job.WorkflowJob;
import org.jenkinsci.plugins.workflow.job.WorkflowRun;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.jvnet.hudson.test.JenkinsRule;
import org.jvnet.hudson.test.junit.jupiter.WithJenkins;

@WithJenkins
class TimestamperIntegrationTest {

    @BeforeEach
    void setUp() {
        System.clearProperty(TimestampNote.getSystemProperty());
    }

    @AfterEach
    void tearDown() {
        System.clearProperty(TimestampNote.getSystemProperty());
    }

    @Test
    void buildWrapper(JenkinsRule r) throws Exception {
        FreeStyleProject project = r.createFreeStyleProject();
        project.getBuildersList().add(Functions.isWindows() ? new BatchFile("echo foo") : new Shell("echo foo"));
        project.getBuildWrappersList().add(new TimestamperBuildWrapper());
        FreeStyleBuild build = r.buildAndAssertSuccess(project);
        r.assertLogContains("foo", build);

        // Fetch the unannotated console output.
        List<String> unannotatedLines = build.getLog(Integer.MAX_VALUE);

        // Fetch the annotated console output.
        HtmlPage page = r.createWebClient().getPage(build, "consoleFull");
        WebClientUtil.waitForJSExec(page.getWebClient());
        HtmlPreformattedText consoleOutput = page.getFirstByXPath("//pre[@class='console-output']");
        String consoleText = consoleOutput.asNormalizedText();
        List<String> annotatedLines =
                new BufferedReader(new StringReader(consoleText)).lines().toList();
        assertEquals(unannotatedLines.size(), annotatedLines.size(), consoleText);

        // Ensure that each line of the annotated console output has a timestamp.
        List<String> annotatedTimestamps = getTimestamps(consoleOutput, "//span[@class='timestamp']");
        assertEquals(annotatedLines.size(), annotatedTimestamps.size(), consoleText);
        for (String annotatedTimestamp : annotatedTimestamps) {
            assertEquals(8, annotatedTimestamp.length(), annotatedTimestamp);
        }

        // Ensure that each line is annotated with nothing other than the timestamp.
        for (int i = 0; i < annotatedLines.size(); i++) {
            String annotatedLine = annotatedLines.get(i);
            String prefix = annotatedTimestamps.get(i) + ' ';
            String unannotatedLine = unannotatedLines.get(i);
            assertEquals(annotatedLine, prefix + unannotatedLine);
        }
    }

    private static List<String> getTimestamps(HtmlPreformattedText consoleOutput, String xpathExpr) {
        List<String> timestamps = new ArrayList<>();

        List<HtmlSpan> nodes = consoleOutput.getByXPath(xpathExpr);
        for (HtmlSpan node : nodes) {
            timestamps.add(node.getTextContent().trim());
        }

        return timestamps;
    }

    @Test
    void timestamperApi(JenkinsRule r) throws Exception {
        FreeStyleProject project = r.createFreeStyleProject();
        project.getBuildersList().add(Functions.isWindows() ? new BatchFile("echo foo") : new Shell("echo foo"));
        project.getBuildWrappersList().add(new TimestamperBuildWrapper());
        FreeStyleBuild build = r.buildAndAssertSuccess(project);
        r.assertLogContains("foo", build);

        List<String> unstampedLines = build.getLog(Integer.MAX_VALUE);
        TimestamperApiTestUtil.timestamperApi(build, unstampedLines);
    }

    @Test
    void timestampNote(JenkinsRule r) throws Exception {
        System.setProperty(TimestampNote.getSystemProperty(), "true");

        FreeStyleProject project = r.createFreeStyleProject();
        project.getBuildersList().add(Functions.isWindows() ? new BatchFile("echo foo") : new Shell("echo foo"));
        project.getBuildWrappersList().add(new TimestamperBuildWrapper());
        FreeStyleBuild build = r.buildAndAssertSuccess(project);
        r.assertLogContains("foo", build);

        List<String> unstampedLines = build.getLog(Integer.MAX_VALUE);
        TimestamperApiTestUtil.timestamperApi(build, unstampedLines);
    }

    @Test
    void modernBuildPageOverflowOptions(JenkinsRule r) throws Exception {
        r.jenkins.setSecurityRealm(r.createDummySecurityRealm());
        User user = User.getOrCreateByIdOrFullName("alice");
        user.addProperty(new UserExperimentalFlagsProperty(Map.of("new-build-page.flag", "true")));

        FreeStyleProject project = r.createFreeStyleProject();
        project.getBuildersList().add(Functions.isWindows() ? new BatchFile("echo foo") : new Shell("echo foo"));
        project.getBuildWrappersList().add(new TimestamperBuildWrapper());
        FreeStyleBuild build = r.buildAndAssertSuccess(project);

        try (JenkinsRule.WebClient wc = r.createWebClient()) {
            wc.login("alice");
            HtmlPage page = wc.getPage(build, "consoleFull");
            WebClientUtil.waitForJSExec(wc);

            assertEquals(
                    0,
                    page.getByXPath("//div[contains(@class,'app-build-content')]//*[@id='timestamper-pane']")
                            .size());

            HtmlElement pane = openOverflowAndGetTimestamperPane(page, wc);
            assertNotNull(pane);

            HtmlInput systemRadio = page.getHtmlElementById("timestamper-systemTime");
            HtmlInput localCheckbox = page.getHtmlElementById("timestamper-localTime");
            HtmlInput elapsedRadio = page.getHtmlElementById("timestamper-elapsedTime");
            assertTrue(systemRadio.isChecked());
            assertTrue(localCheckbox.isChecked());
            assertFalse(localCheckbox.isDisabled());
            assertNotNull(pane.getFirstByXPath(".//a[contains(@class,'timestamper-plain-text')]"));

            ScriptResult arrowResult = page.executeJavaScript("(() => {"
                    + "const radio = document.getElementById('timestamper-systemTime');"
                    + "const ev = new KeyboardEvent('keydown', { key: 'ArrowDown', bubbles: true, cancelable: true });"
                    + "radio.dispatchEvent(ev);"
                    + "return ev.defaultPrevented;"
                    + "})()");
            assertEquals(Boolean.FALSE, arrowResult.getJavaScriptResult());

            ScriptResult enterResult = page.executeJavaScript("(() => {"
                    + "const item = document.querySelector('.app-build-overflow .jenkins-dropdown__item');"
                    + "if (item) { item.classList.add('jenkins-dropdown__item--selected'); }"
                    + "const radio = document.getElementById('timestamper-systemTime');"
                    + "const ev = new KeyboardEvent('keydown', { key: 'Enter', bubbles: true, cancelable: true });"
                    + "radio.dispatchEvent(ev);"
                    + "return ev.defaultPrevented;"
                    + "})()");
            assertEquals(Boolean.FALSE, enterResult.getJavaScriptResult());

            page = elapsedRadio.click();
            WebClientUtil.waitForJSExec(wc);

            pane = openOverflowAndGetTimestamperPane(page, wc);
            assertNotNull(pane);
            elapsedRadio = page.getHtmlElementById("timestamper-elapsedTime");
            localCheckbox = page.getHtmlElementById("timestamper-localTime");
            assertTrue(elapsedRadio.isChecked());
            assertTrue(localCheckbox.isDisabled());

            // Also verify the overflow dropdown works on the modern build overview page.
            HtmlPage overviewPage = wc.getPage(build);
            WebClientUtil.waitForJSExec(wc);
            assertNotNull(openOverflowAndGetTimestamperPane(overviewPage, wc));
        }
    }

    @Test
    void modernBuildPagePreOpenedOverflowUsesOverflowMode(JenkinsRule r) throws Exception {
        r.jenkins.setSecurityRealm(r.createDummySecurityRealm());
        User user = User.getOrCreateByIdOrFullName("alice");
        user.addProperty(new UserExperimentalFlagsProperty(Map.of("new-build-page.flag", "true")));

        WorkflowJob project = r.createProject(WorkflowJob.class);
        project.setDefinition(new CpsFlowDefinition(
                "node {\n"
                        + "  echo 'before'\n"
                        + "  waitUntil(initialRecurrencePeriod: 50) {\n"
                        + "    fileExists 'continue'\n"
                        + "  }\n"
                        + "  timestamps {\n"
                        + "    echo 'after'\n"
                        + "  }\n"
                        + "}\n",
                true));

        QueueTaskFuture<WorkflowRun> future = project.scheduleBuild2(0);
        WorkflowRun build = future.waitForStart();
        r.waitForMessage("before", build);

        try (JenkinsRule.WebClient wc = r.createWebClient()) {
            wc.login("alice");
            HtmlPage page = wc.getPage(build, "console");
            WebClientUtil.waitForJSExec(wc);

            assertEquals(
                    0, page.getByXPath("//span[contains(@class,'timestamp')]").size());

            HtmlButton overflowButton = page.getFirstByXPath(
                    "//div[contains(@class,'app-build-bar__controls')]//button[@data-dropdown='true']");
            assertNotNull(overflowButton);
            overflowButton.mouseOver();
            overflowButton.click();
            WebClientUtil.waitForJSExec(wc);

            assertNotNull(page.getFirstByXPath("//div[contains(@class,'app-build-overflow')]//div[@id='side-panel']"));

            r.jenkins.getWorkspaceFor(project).child("continue").write("go", "UTF-8");
            r.assertBuildStatusSuccess(future.get());

            HtmlElement pane = null;
            for (int i = 0; i < 40; i++) {
                WebClientUtil.waitForJSExec(wc);
                pane = page.getFirstByXPath(
                        "//div[contains(@class,'app-build-overflow')]//div[@id='side-panel']//*[@id='timestamper-pane']");
                if (pane != null) {
                    break;
                }
                Thread.sleep(100);
            }
            assertNotNull(pane);
            assertTrue(
                    pane.getAttribute("class").contains("timestamper-overflow-pane"),
                    "Expected overflow mode pane but got class: " + pane.getAttribute("class"));
        } finally {
            if (r.jenkins.getWorkspaceFor(project) != null) {
                r.jenkins.getWorkspaceFor(project).child("continue").write("go", "UTF-8");
            }
        }
    }

    private static HtmlElement openOverflowAndGetTimestamperPane(HtmlPage page, JenkinsRule.WebClient wc)
            throws Exception {
        HtmlButton overflowButton = page.getFirstByXPath(
                "//div[contains(@class,'app-build-bar__controls')]//button[@data-dropdown='true']");
        assertNotNull(overflowButton);
        overflowButton.mouseOver();
        overflowButton.click();
        WebClientUtil.waitForJSExec(wc);
        return page.getFirstByXPath(
                "//div[contains(@class,'app-build-overflow')]//div[@id='side-panel']//*[@id='timestamper-pane']");
    }
}
