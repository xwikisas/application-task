/*
 * See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * This is free software; you can redistribute it and/or modify it
 * under the terms of the GNU Lesser General Public License as
 * published by the Free Software Foundation; either version 2.1 of
 * the License, or (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with this software; if not, write to the Free
 * Software Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA
 * 02110-1301 USA, or see the FSF site: http://www.fsf.org.
 */
package com.xwiki.task.test.ui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.apache.commons.httpclient.UsernamePasswordCredentials;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.xwiki.contrib.application.task.test.po.KanbanBoardMacro;
import org.xwiki.contrib.application.task.test.po.KanbanBoardMacroPage;
import org.xwiki.contrib.application.task.test.po.KanbanColumn;
import org.xwiki.contrib.application.task.test.po.TaskAdminPage;
import org.xwiki.contrib.application.task.test.po.TaskElement;
import org.xwiki.contrib.application.task.test.po.TaskManagerHomePage;
import org.xwiki.contrib.application.task.test.po.TaskManagerInlinePage;
import org.xwiki.contrib.application.task.test.po.TaskManagerViewPage;
import org.xwiki.contrib.application.task.test.po.ViewPageWithTasks;
import org.xwiki.livedata.test.po.TableLayoutElement;
import org.xwiki.model.reference.DocumentReference;
import org.xwiki.model.reference.EntityReference;
import org.xwiki.model.reference.LocalDocumentReference;
import org.xwiki.model.reference.WikiReference;
import org.xwiki.panels.test.po.ApplicationsPanel;
import org.xwiki.test.docker.junit5.ExtensionOverride;
import org.xwiki.test.docker.junit5.TestLocalReference;
import org.xwiki.test.docker.junit5.TestReference;
import org.xwiki.test.docker.junit5.UITest;
import org.xwiki.test.docker.junit5.WikisSource;
import org.xwiki.test.ui.TestUtils;
import org.xwiki.rest.model.jaxb.Page;
import org.xwiki.test.ui.po.CopyOrRenameOrDeleteStatusPage;
import org.xwiki.test.ui.po.CopyPage;
import org.xwiki.test.ui.po.CreatePagePage;
import org.xwiki.test.ui.po.RenamePage;
import org.xwiki.test.ui.po.ViewPage;
import org.xwiki.test.ui.po.editor.WikiEditPage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UI tests for the Task Manager application.
 *
 * @version $Id$
 * @since 2.6
 */
@UITest(
    // Needed for the dependency to the mentions macro that uses solr.
    extraJARs = {
        "org.xwiki.platform:xwiki-platform-eventstream-store-solr:15.10",
        "com.xwiki.date:macro-date-api",
        "com.xwiki.date:macro-date-default"
    },
    extensionOverrides = { @ExtensionOverride(extensionId = "com.google.code.findbugs:jsr305", overrides = {
    "features=com.google.code.findbugs:annotations" }) }, resolveExtraJARs = true)
class TaskManagerIT
{
    private final LocalDocumentReference pageWithTaskMacros = new LocalDocumentReference("Main", "Test");

    private final LocalDocumentReference pageWithComplexTaskMacros = new LocalDocumentReference("Main", "Test2");

    private final LocalDocumentReference pageWithTaskRaport = new LocalDocumentReference("Main", "Test3");

    private final LocalDocumentReference docWithTaskboxes = new LocalDocumentReference("Taskboxes", "WebHome");

    private final LocalDocumentReference pageWithMultiUserTask = new LocalDocumentReference("Main", "MultiUser");

    private final LocalDocumentReference pageWithKanbanBoard = new LocalDocumentReference("Main", "KanbanBoard");

    private static final String SIMPLE_TASKS = "{{task reference=\"Task_1\"}}Do this{{/task}}\n\n"
        + "{{task reference=\"Task_2\" status=\"Done\"}}Do this as well{{/task}}";

    private static final String COMPLEX_TASKS =
        "{{task reference=\"Task_3\" reporter=\"XWiki.Admin\" createDate=\"2023/01/01 12:00\" status=\"Done\" "
            + "completeDate=\"2023/01/01 12:00\"}}"
            + "Do this {{mention reference=\"XWiki.Admin\"/}} as late as {{date value=\"2023/01/01 12:00\"/}}"
            + "{{/task}}";

    private static final String MULTI_USER_TASK = "{{task reference=\"Task_4\" createDate=\"2025/04/28 14:51\" "
        + "reporter=\"XWiki.afarcasi\"}}\n {{mention reference=\"XWiki.rob\" style=\"FULL_NAME\" "
        + "anchor=\"XWiki-afarcasi-v7dmha\"/}} {{mention reference=\"XWiki.tod\" style=\"FULL_NAME\" "
        + "anchor=\"XWiki-tcaras-mz6chz\"/}} \n {{/task}}";

    private static final String TASK_REPORT_MACRO = "{{task-report /}}";

    private static final String USER_NAME = "BOB";

    private static final String SIMPLE_USER_NAME = "InlineTasksViewer";

    private static final String SIMPLE_USER_PASSWORD = "password";

    private static final String specialCharactersTask =
        "{{task reference=\"TTe$t with #special + ch@rs - test. It's ^a test! Test ~1 = and (2) & {3}, [4]."
            + " 100% a test 1; 2` 3; 5\"}}TTe$t with #special + ch@rs - test. It's ^a test! Test ~1 = and (2) & {3}, [4]."
            + " 100% a test 1; 2` 3; 5{{/task}}\n";

    private final LocalDocumentReference pageWithSpecialCharactersTask =
        new LocalDocumentReference("Main", "SpecialCharactersTest");

    @BeforeAll
    void setup(TestUtils setup)
    {
        setup.loginAsSuperAdmin();
        setup.deletePage(pageWithTaskMacros);
        setup.deletePage(pageWithComplexTaskMacros);
        // Simple users don't see hidden pages, unlike superadmin.
        setup.createUser(SIMPLE_USER_NAME, SIMPLE_USER_PASSWORD, "");
    }

    @AfterAll
    void teardown(TestUtils setup)
    {
        setup.loginAsSuperAdmin();
        setup.deletePage(pageWithTaskMacros);
        setup.deletePage(pageWithComplexTaskMacros);
        setup.deletePage(pageWithMultiUserTask);
        setup.deletePage(pageWithKanbanBoard);
        setup.deletePage(new DocumentReference("xwiki", "XWiki", SIMPLE_USER_NAME));
    }

    @Test
    @Order(10)
    void applicationsPanelEntry(TestUtils setup)
    {
        // Navigate to the Task Manager application by clicking in the Application Panel.
        // This verifies that the Task Manager application is registered in the Applications Panel.
        // It also verifies that the Translation is registered properly.
        ApplicationsPanel applicationPanel = ApplicationsPanel.gotoPage();
        ViewPage vp = applicationPanel.clickApplication("Task Manager");

        // Verify we're on the right page!
        assertEquals(TaskManagerHomePage.getSpace(), vp.getMetaDataValue("space"));
        assertEquals(TaskManagerHomePage.getPage(), vp.getMetaDataValue("page"));
    }

    @ParameterizedTest
    @WikisSource(extensions = "com.xwiki.task:application-task-ui")
    @Order(20)
    void simpleTaskMacros(WikiReference wiki, TestUtils setup)
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithTaskMacros, wiki);
        setup.createPage(testRef, SIMPLE_TASKS, pageWithTaskMacros.getName());
        System.out.println("Test123" + testRef);
        ViewPageWithTasks page = new ViewPageWithTasks();
        // Check first, unchecked macro.
        assertEquals("Do this", page.getTaskMacroContent(0));
        assertEquals("#1", page.getTaskMacroLink(0).getText());
        assertTrue(page.getTaskMacroLink(0).getAttribute("href").contains("/view/Task_1"));
        assertFalse(page.isTaskMacroCheckboxChecked(0));
        page.clickTaskMacroCheckbox(0);
        // Check second, checked macro.
        assertEquals("Do this as well", page.getTaskMacroContent(1));
        assertEquals("#2", page.getTaskMacroLink(1).getText());
        assertTrue(page.getTaskMacroLink(1).getAttribute("href").contains("/view/Task_2"));
        assertTrue(page.isTaskMacroCheckboxChecked(1));
        page.clickTaskMacroCheckbox(1);
        // Refresh the page and make sure the changes are saved.
        setup.getDriver().navigate().refresh();
        page = new ViewPageWithTasks();
        assertTrue(page.isTaskMacroCheckboxChecked(0));
        assertFalse(page.isTaskMacroCheckboxChecked(1));
    }

    @ParameterizedTest
    @WikisSource()
    @Order(30)
    void taskManagerHomePage(WikiReference wiki, TestUtils setup) throws Exception
    {
        setup.setCurrentWiki(wiki.getName());
        TaskManagerHomePage taskManagerHomePage = TaskManagerHomePage.gotoPage();
        TableLayoutElement tableLayout = taskManagerHomePage.getTaskLiveDataTable();
        assertEquals(2, tableLayout.countRows());
        assertEquals("Do this", tableLayout.getCell("Task", 1).getText());
        assertEquals("Done", tableLayout.getCell("Status", 1).getText());
        assertEquals("Do this as well", tableLayout.getCell("Task", 2).getText());
        assertEquals("In Progress", tableLayout.getCell("Status", 2).getText());
        // The Information pane links to the included TaskManager.HomeContent page, which can't be reached otherwise.
        assertEquals(List.of("Task Manager Home Content"), taskManagerHomePage.getIncludedPages());

        // The home page displays the content of TaskManager.HomeContent, which the administrators can edit.
        DocumentReference homeContentRef = new DocumentReference(wiki.getName(), "TaskManager", "HomeContent");
        Page homeContent = setup.rest().get(homeContentRef);
        String defaultContent = homeContent.getContent();
        try {
            homeContent.setContent("Customized home page");
            setup.rest().save(homeContent);
            taskManagerHomePage = TaskManagerHomePage.gotoPage();
            assertEquals("Customized home page", taskManagerHomePage.getContent());
        } finally {
            homeContent.setContent(defaultContent);
            setup.rest().save(homeContent);
        }
    }

    @ParameterizedTest
    @WikisSource()
    @Order(40)
    void complexTaskMacros(WikiReference wiki, TestUtils setup)
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithComplexTaskMacros, wiki);
        setup.createPage(testRef, COMPLEX_TASKS, pageWithComplexTaskMacros.getName());
        ViewPageWithTasks page = new ViewPageWithTasks();
        assertEquals("Do this @Admin as late as 2023/01/01 12:00", page.getTaskMacroContent(0));
        assertEquals("#3", page.getTaskMacroLink(0).getText());
        assertTrue(page.getTaskMacroLink(0).getAttribute("href").contains("/view/Task_3"));
        assertTrue(page.isTaskMacroCheckboxChecked(0));
        page.getTaskMacroLink(0).click();
        TaskManagerViewPage viewPage = new TaskManagerViewPage();
        assertEquals("01/01/2023 12:00:00", viewPage.getCreateDate());
        assertEquals("01/01/2023 12:00:00", viewPage.getCompletionDate());
        assertEquals("01/01/2023 12:00:00", viewPage.getDueDate());
        assertEquals("Admin", viewPage.getAssignee());
        assertEquals("Admin", viewPage.getReporter());
        assertEquals("Done", viewPage.getStatus());
    }

    @ParameterizedTest
    @WikisSource()
    void multiUserTask(WikiReference wiki, TestUtils setup)
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithMultiUserTask, wiki);

        setup.createPage(testRef, MULTI_USER_TASK, testRef.getName());
        ViewPageWithTasks page = new ViewPageWithTasks();
        page.getTaskMacroLink(0).click();
        TaskManagerViewPage viewPage = new TaskManagerViewPage();
        assertEquals("rob,tod", viewPage.getAssignee());
        viewPage.edit();
        TaskManagerInlinePage inlinePage = new TaskManagerInlinePage();
        inlinePage.waitUntilPageIsReady();
        inlinePage.appendAssignee("bob");
        inlinePage.clickSaveAndView();
        setup.gotoPage(testRef);
        ViewPageWithTasks viewPageWithTaskMacro = new ViewPageWithTasks();
        assertEquals("@rob @tod\n@bob", viewPageWithTaskMacro.getTaskMacroContent(0).strip());
        setup.deletePage(pageWithMultiUserTask);
    }

    @ParameterizedTest
    @WikisSource()
    @Order(50)
    void taskMacroAndTaskPageRelation(WikiReference wiki, TestUtils setup)
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithComplexTaskMacros, wiki);
        setup.gotoPage(testRef);
        ViewPageWithTasks page = new ViewPageWithTasks();
        page.getTaskMacroLink(0).click();
        TaskManagerViewPage viewPage = new TaskManagerViewPage();
        viewPage.edit();
        TaskManagerInlinePage inlinePage = new TaskManagerInlinePage();
        inlinePage.waitUntilPageIsReady();
        // Changing a property of the page should change the macro call.
        inlinePage.setStatus("ToDo");
        inlinePage.setAssignee("XWiki.Teo");
        inlinePage.setDueDate("30/10/2025 14:25:00");
        inlinePage.clickSaveAndView();
        setup.gotoPage(testRef);
        ViewPageWithTasks viewPageWithTaskMacro = new ViewPageWithTasks();
        TaskElement taskElement = viewPageWithTaskMacro.getTasks().get(0);
        assertFalse(taskElement.isChecked());
        assertEquals("@Teo", taskElement.getAssignee());
        assertEquals("2025/10/30 14:25", taskElement.getDueDate());
        // Toggling the checkbox should change the status of the task page.
        taskElement.toggleCheckbox();
        viewPage = taskElement.goToTaskPage();
        assertEquals("Done", viewPage.getStatus());
        // Removing the mention and date macro should remove the assignee and due date from the task page.
        String complexMacroSimplified =
            "{{task reference=\"Task_3\" reporter=\"XWiki.Admin\" createDate=\"2023/01/01 12:00\" status=\"Done\" "
                + "completeDate=\"2023/01/01 12:00\"}}"
                + "Do this"
                + "{{/task}}";
        setContentToPage(setup, testRef, complexMacroSimplified);
        viewPageWithTaskMacro = new ViewPageWithTasks();
        viewPageWithTaskMacro.getTasks().get(0).goToTaskPage();
        viewPage = new TaskManagerViewPage();
        assertEquals("", viewPage.getAssignee());
        assertEquals("", viewPage.getDueDate());
        // Reset the macro.
        setContentToPage(setup, testRef, COMPLEX_TASKS);
    }

    private void setContentToPage(TestUtils setup, EntityReference testRef, String content)
    {
        setup.gotoPage(testRef);
        ViewPageWithTasks viewPageWithTaskMacro = new ViewPageWithTasks();
        WikiEditPage editPage = viewPageWithTaskMacro.editWiki();
        editPage.clearContent();
        editPage.setContent(content);
        editPage.clickSaveAndView(true);
    }

    @ParameterizedTest
    @WikisSource()
    @Order(60)
    void taskReport(WikiReference wiki, TestUtils setup)
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithTaskRaport, wiki);
        setup.createPage(testRef, TASK_REPORT_MACRO);
        ViewPageWithTasks viewPage = new ViewPageWithTasks();
        TableLayoutElement taskReport = viewPage.getTaskReportLivedataTable(0);
        taskReport.waitUntilReady();
        assertEquals(3, taskReport.countRows());
        assertEquals("#1\nDo this", taskReport.getCell("Task", 1).getText());
        assertEquals("-", taskReport.getCell("Deadline", 1).getText());
        assertEquals("", taskReport.getCell("Assignee", 1).getText());
        assertEquals(pageWithTaskMacros.getName(), taskReport.getCell("Location", 1).getText());
        assertEquals("#3\nDo this @Admin as late as 2023/01/01 12:00", taskReport.getCell("Task", 3).getText());
        assertEquals("01/01/2023 12:00:00", taskReport.getCell("Deadline", 3).getText());
        assertEquals("Admin", taskReport.getCell("Assignee", 3).getText());
        assertEquals(pageWithComplexTaskMacros.getName(), taskReport.getCell("Location", 3).getText());
    }

    @ParameterizedTest
    @WikisSource()
    @Order(62)
    void inlineTasksDisplayedToSimpleUsers(WikiReference wiki, TestUtils setup)
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference kanbanRef = new DocumentReference(pageWithKanbanBoard, wiki);
        setup.createPage(kanbanRef, "{{kanbanboard/}}");
        int kanbanCards = countKanbanCards();

        // The inline tasks are hidden pages, but all the macros listing tasks should display them, even to users that
        // don't display hidden pages.
        setup.login(SIMPLE_USER_NAME, SIMPLE_USER_PASSWORD);
        try {
            assertEquals(3, TaskManagerHomePage.gotoPage().getTaskLiveDataTable().countRows());

            setup.gotoPage(new DocumentReference(pageWithTaskRaport, wiki));
            TableLayoutElement taskReport = new ViewPageWithTasks().getTaskReportLivedataTable(0);
            taskReport.waitUntilReady();
            assertEquals(3, taskReport.countRows());

            setup.gotoPage(kanbanRef);
            assertEquals(kanbanCards, countKanbanCards());
        } finally {
            setup.loginAsSuperAdmin();
        }
    }

    private int countKanbanCards()
    {
        KanbanBoardMacro board = new KanbanBoardMacroPage().getKanbanMacro();
        int count = 0;
        for (KanbanColumn column : board.getColumns()) {
            count += column.getTaskCards().size();
        }
        return count;
    }

    @ParameterizedTest
    @WikisSource()
    @Order(63)
    void copyPage(WikiReference wiki, TestUtils setup) throws Exception
    {
        setup.setCurrentWiki(wiki.getName());

        DocumentReference testRef = new DocumentReference(new LocalDocumentReference(Arrays.asList("Main",
            "CopyMovePage"), "WebHome"), wiki);
        setup.createPage(testRef, "{{task reference=\"/Tasks/Task_1\"}}Hello{{/task}}", "CopyMovePage");
        // Copying a page containing tasks should update their ids and change their owners.
        setup.gotoPage(testRef);
        // Gather all task ids for comparison.
        ViewPageWithTasks viewPage = new ViewPageWithTasks();
        List<String> macroids = new ArrayList<>();
        for (int i = 0; i < viewPage.getTaskMacros().size(); i++) {
            macroids.add(viewPage.getTaskMacroLink(i).getText());
        }
        // Copy page.
        CopyPage copyPage = viewPage.copy();
        copyPage.getDocumentPicker().setTitle("Copy");

        CopyOrRenameOrDeleteStatusPage statusPage = copyPage.clickCopyButton();
        statusPage.waitUntilFinished();
        statusPage.gotoNewPage();
        // Gather all task ids for comparison.
        viewPage = new ViewPageWithTasks();
        List<String> copiedMacros = new ArrayList<>();
        for (int i = 0; i < viewPage.getTaskMacros().size(); i++) {
            copiedMacros.add(viewPage.getTaskMacroLink(i).getText());
        }
        // Make sure they are not the same.
        assertNotEquals(macroids, copiedMacros);
        assertEquals(macroids.size(), copiedMacros.size());
        // Make sure the owner was also changed.
        viewPage.getTaskMacroLink(0).click();
        TaskManagerViewPage objPage = new TaskManagerViewPage();
        assertEquals("Copy", objPage.getOwner());
        setup.deletePage(testRef);
    }

    @Test
    @Order(64)
    void configurationPagesAreEditedByAdministratorsOnly(TestUtils setup) throws Exception
    {
        UsernamePasswordCredentials adminCredentials =
            setup.setDefaultCredentials(new UsernamePasswordCredentials(SIMPLE_USER_NAME, SIMPLE_USER_PASSWORD));
        try {
            for (String pageName : List.of("Administration", "TaskReferenceRelativizerJob", "HomeContent")) {
                Page page = setup.rest().get(new DocumentReference("xwiki", "TaskManager", pageName));
                page.setTitle("Changed by a simple user");
                // The save is refused.
                setup.rest().save(page, 401);
            }
        } finally {
            setup.setDefaultCredentials(adminCredentials);
        }
    }

    @ParameterizedTest
    @WikisSource()
    @Order(68)
    void movePage(WikiReference wiki, TestUtils setup) throws Exception
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef =
            new DocumentReference(new LocalDocumentReference(Arrays.asList("Main", "Copy"), "WebHome"), wiki);
        setup.gotoPage(testRef);
        // Gather all task ids for comparison.
        ViewPageWithTasks viewPage = new ViewPageWithTasks();
        List<String> macroids = new ArrayList<>();
        for (int i = 0; i < viewPage.getTaskMacros().size(); i++) {
            macroids.add(viewPage.getTaskMacroLink(i).getText());
        }
        // Rename page.
        RenamePage movedPage = viewPage.rename();
        movedPage.getDocumentPicker().setTitle("Rename");
        CopyOrRenameOrDeleteStatusPage statusPage = movedPage.clickRenameButton();
        statusPage.waitUntilFinished().gotoNewPage();
        // Gather all task ids for comparison.
        viewPage = new ViewPageWithTasks();
        List<String> movedIds = new ArrayList<>();
        for (int i = 0; i < viewPage.getTaskMacros().size(); i++) {
            movedIds.add(viewPage.getTaskMacroLink(i).getText());
        }
        // Make sure they are the same since they were moved altogether.
        assertEquals(macroids, movedIds);
        assertEquals(macroids.size(), movedIds.size());
        // Make sure the owner was changed.
        viewPage.getTaskMacroLink(0).click();
        TaskManagerViewPage objPage = new TaskManagerViewPage();
        assertEquals("Rename", objPage.getOwner());

        DocumentReference newRef =
            new DocumentReference(new LocalDocumentReference(Arrays.asList("Main", "Rename"), "WebHome"), wiki);
        setup.deletePage(newRef);
    }

    @ParameterizedTest
    @WikisSource()
    @Order(70)
    void deleteTaskPage(WikiReference wiki, TestUtils setup) throws Exception
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithTaskMacros, wiki);
        // Deleting the page that contains task macros should also delete the task pages.
        setup.gotoPage(testRef);
        assertTrue(setup.pageExists("Task_1", "WebHome"));
        assertTrue(setup.pageExists("Task_2", "WebHome"));
        setup.deletePage(testRef);
        assertFalse(setup.pageExists("Task_1", "WebHome"));
        assertFalse(setup.pageExists("Task_2", "WebHome"));
    }

    @ParameterizedTest
    @WikisSource()
    @Order(80)
    void deleteTaskMacro(WikiReference wiki, TestUtils setup) throws Exception
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithComplexTaskMacros, wiki);
        // Deleting a task page should also delete the task macro from the owner page.
        setup.gotoPage(testRef);
        ViewPageWithTasks viewPage = new ViewPageWithTasks();
        assertEquals(1, viewPage.getTaskMacros().size());
        viewPage.getTaskMacroLink(0).click();
        ViewPage taskPage = new ViewPage();
        taskPage.deletePage().confirmDeletePage();
        setup.gotoPage(testRef);
        viewPage = new ViewPageWithTasks();
        assertEquals(0, viewPage.getTaskMacros().size());
    }

    @ParameterizedTest
    @WikisSource()
    @Order(90)
    void checkboxMacro(WikiReference wiki, TestUtils setup,
        TestLocalReference testLocalReference, TestReference testReference)
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(docWithTaskboxes, wiki);
        setup.createPage(testRef, "{{checkbox id=\"someId\"}}Hello there{{/checkbox}}");
        ViewPageWithTasks viewPageWithTasks = new ViewPageWithTasks();
        assertEquals("Hello there", viewPageWithTasks.getTaskMacroContent(0));
        assertEquals(false, viewPageWithTasks.isTaskMacroCheckboxChecked(0));
        viewPageWithTasks.clickTaskMacroCheckbox(0);

        WikiEditPage editPage = viewPageWithTasks.editWiki();
        assertEquals("{{checkbox id=\"someId\" checked=\"true\"}}\nHello there\n{{/checkbox}}", editPage.getContent());
        editPage.clickSaveAndView(true);
        viewPageWithTasks = new ViewPageWithTasks();
        assertEquals(true, viewPageWithTasks.isTaskMacroCheckboxChecked(0));
    }

    @Test
    @Order(100)
    void deleteAdminDefaults(TestUtils testUtils)
    {
        testUtils.setGlobalRights("", "XWiki." + USER_NAME, "admin", true);
        testUtils.createUserAndLogin(USER_NAME, "password");
        TaskAdminPage taskAdminPage = TaskAdminPage.gotoPage();
        taskAdminPage.forceEdit();
        List<String> ids = List.of("#projectTable", "#statusTable", "#severityTable");
        List<Integer> expectedResults = List.of(1, 3, 3);
        for (int i = 0; i < ids.size(); i++) {
            assertEquals(expectedResults.get(i), taskAdminPage.countSectionElements(ids.get(i)));
        }

        // Adding a project, status or severity with the name of an existing one, case-insensitive, is refused.
        taskAdminPage.addNewProject("other");
        assertEquals(List.of("A project named \"other\" already exists."), taskAdminPage.getErrorMessages());
        taskAdminPage.forceEdit();
        taskAdminPage.addNewStatus("TODO", 4);
        assertEquals(List.of("A status named \"TODO\" already exists."), taskAdminPage.getErrorMessages());
        taskAdminPage.forceEdit();
        taskAdminPage.addNewSeverity(" High ");
        assertEquals(List.of("A priority named \" High \" already exists."), taskAdminPage.getErrorMessages());
        taskAdminPage = TaskAdminPage.gotoPage();
        taskAdminPage.forceEdit();
        for (int i = 0; i < ids.size(); i++) {
            assertEquals(expectedResults.get(i), taskAdminPage.countSectionElements(ids.get(i)));
        }

        // Release the lock taken on the configuration page, which would otherwise keep the next tests from displaying
        // the Task Manager administration section.
        testUtils.gotoPage(new LocalDocumentReference("TaskManager", "Administration"), "cancel");
    }

    @Test
    @Order(110)
    void projectRestrictions(TestUtils setup)
    {
        setup.loginAsSuperAdmin();
        // Tasks can be created outside the TaskManager space, so the space of a project doesn't have to be in it.
        DocumentReference allowedTask = new DocumentReference("xwiki", "ProjectRestrictionAllowed", "Task");
        DocumentReference otherTask =
            new DocumentReference("xwiki", Arrays.asList("TaskManager", "ProjectRestrictionOther"), "Task");
        String spaceProject = "SpaceProject";
        String userProject = "UserProject";
        createProject(setup, spaceProject, "spaces", "ProjectRestrictionAllowed.WebHome");
        createProject(setup, userProject, "spaces", "ProjectRestrictionAllowed.WebHome", "users",
            "XWiki." + SIMPLE_USER_NAME);
        createTask(setup, allowedTask);
        createTask(setup, otherTask);

        // Superadmin is not a user of any project, so only the location of the task matters.
        List<String> projects = getAssignableProjects(setup, otherTask);
        assertTrue(projects.contains("Other"));
        assertFalse(projects.contains(spaceProject));
        assertFalse(projects.contains(userProject));

        projects = getAssignableProjects(setup, allowedTask);
        assertTrue(projects.contains(spaceProject));
        assertTrue(projects.contains(userProject));

        // A task created from the UI is created in the chosen location, even outside the TaskManager space.
        CreatePagePage createPage = TaskManagerHomePage.gotoPage().createPage();
        createPage.getDocumentPicker().setTitle("ProjectRestrictionUITask");
        createPage.setTemplate("TaskManager.TaskManagerTemplates.TaskManagerTemplateProvider");
        createPage.getDocumentPicker().setParent("ProjectRestrictionAllowed");
        createPage.clickCreate();
        TaskManagerInlinePage inlinePage = new TaskManagerInlinePage();
        assertTrue(inlinePage.getProjects().contains(spaceProject));
        inlinePage.setProject(spaceProject);
        ViewPage uiTaskPage = inlinePage.clickSaveAndView();
        assertEquals("ProjectRestrictionAllowed", uiTaskPage.getMetaDataValue("space"));
        DocumentReference uiTask =
            new DocumentReference("xwiki", "ProjectRestrictionAllowed", uiTaskPage.getMetaDataValue("page"));

        // The users of a project can assign it wherever the task is located.
        setup.login(SIMPLE_USER_NAME, SIMPLE_USER_PASSWORD);
        projects = getAssignableProjects(setup, otherTask);
        assertFalse(projects.contains(spaceProject));
        assertTrue(projects.contains(userProject));

        setup.loginAsSuperAdmin();
        setup.deletePage(allowedTask);
        setup.deletePage(otherTask);
        setup.deletePage(uiTask);
        setup.deletePage(new DocumentReference("xwiki", "TaskManager", "Project_" + spaceProject));
        setup.deletePage(new DocumentReference("xwiki", "TaskManager", "Project_" + userProject));
    }

    private void createProject(TestUtils setup, String name, Object... properties)
    {
        DocumentReference projectReference = new DocumentReference("xwiki", "TaskManager", "Project_" + name);
        setup.createPage(projectReference, "", name);
        Object[] objectProperties = new Object[properties.length + 2];
        objectProperties[0] = "project";
        objectProperties[1] = name;
        System.arraycopy(properties, 0, objectProperties, 2, properties.length);
        setup.addObject(projectReference, "TaskManager.ProjectClass", objectProperties);
    }

    private void createTask(TestUtils setup, DocumentReference taskReference)
    {
        setup.createPage(taskReference, "", "ProjectRestrictionTask");
        setup.addObject(taskReference, "TaskManager.TaskManagerClass", "name", "ProjectRestrictionTask");
    }

    private List<String> getAssignableProjects(TestUtils setup, DocumentReference taskReference)
    {
        // The task is edited instead of being created because simple users can't change the location of a new page
        // from the create page.
        setup.gotoPage(taskReference, "edit");
        TaskManagerInlinePage inlinePage = new TaskManagerInlinePage();
        List<String> projects = inlinePage.getProjects();
        inlinePage.clickCancel();
        return projects;
    }

    @ParameterizedTest
    @WikisSource()
    @Order(120)
    void specialCharactersTaskNameAndContent(WikiReference wiki, TestUtils setup) throws Exception
    {
        setup.setCurrentWiki(wiki.getName());
        DocumentReference testRef = new DocumentReference(pageWithSpecialCharactersTask, wiki);
        setup.createPage(testRef, specialCharactersTask);

        ViewPageWithTasks viewPage = new ViewPageWithTasks();
        assertEquals(1, viewPage.getTaskMacros().size());

        assertEquals("TTe$t with #special + ch@rs - test. It's ^a test! Test 1 = and (2) & {3}, [4]. 100% a test 1; "
            + "2` 3; 5", viewPage.getTaskMacroContent(0));

        setup.deletePage(pageWithSpecialCharactersTask);
    }
}
