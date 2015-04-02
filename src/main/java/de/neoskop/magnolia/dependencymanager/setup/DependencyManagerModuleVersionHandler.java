package de.neoskop.magnolia.dependencymanager.setup;

import info.magnolia.module.DefaultModuleVersionHandler;
import info.magnolia.module.InstallContext;
import info.magnolia.module.delta.ModuleBootstrapTask;
import info.magnolia.module.delta.Task;

import java.util.ArrayList;
import java.util.List;

/**
 * This class is optional and lets you manager the versions of your module,
 * by registering "deltas" to maintain the module's configuration, or other type of content.
 * If you don't need this, simply remove the reference to this class in the module descriptor xml.
 */
public class DependencyManagerModuleVersionHandler extends DefaultModuleVersionHandler {
    protected List<Task> getStartupTasks(InstallContext installContext) {
        List<Task> tasks = new ArrayList<Task>(super.getStartupTasks(installContext));
        tasks.add(new ModuleBootstrapTask());
        return tasks;
    }
}
