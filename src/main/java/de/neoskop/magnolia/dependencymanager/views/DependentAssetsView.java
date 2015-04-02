package de.neoskop.magnolia.dependencymanager.views;

import com.google.common.base.Joiner;
import com.mycila.inject.internal.guava.collect.Sets;
import com.vaadin.data.Item;
import com.vaadin.server.Sizeable.Unit;
import com.vaadin.ui.*;
import de.neoskop.magnolia.dependencymanager.services.ContentDependencyService;
import de.neoskop.magnolia.dependencymanager.services.NodeHolder;
import info.magnolia.i18nsystem.SimpleTranslator;
import info.magnolia.ui.api.location.LocationController;
import info.magnolia.ui.api.view.View;
import info.magnolia.ui.contentapp.detail.DetailLocation;
import info.magnolia.ui.contentapp.detail.DetailView;

import javax.jcr.Node;
import javax.jcr.RepositoryException;
import java.util.Map;
import java.util.Set;

public class DependentAssetsView implements View {
    private static final long serialVersionUID = 520774958678054473L;
    private static final String TYPE_PROPERTY = "type";
    private static final String PATH_PROPERTY = "path";
    private static final String PAGES_PROPERTY = "pages";

    private VerticalLayout layout = new VerticalLayout();
    private HorizontalLayout toolbar = new HorizontalLayout();
    private Table table = new Table();
    private CheckBox checkbox = new CheckBox("Include subpages");
    private ContentDependencyService contentDependencyService;
    private SimpleTranslator i18n;
    private String nodePath;
    private LocationController locationController;

    public DependentAssetsView(SimpleTranslator i18n, ContentDependencyService contentDependencyService, LocationController locationController) {
        this.i18n = i18n;
        this.contentDependencyService = contentDependencyService;
        this.locationController = locationController;

        layout.setSizeFull();
        layout.addStyleName("workbench");
        layout.setMargin(true);
        layout.setSpacing(true);

        table.addContainerProperty(TYPE_PROPERTY, Label.class, null);
        table.addContainerProperty(PATH_PROPERTY, String.class, null);
        table.addContainerProperty(PAGES_PROPERTY, String.class, null);

        table.setColumnExpandRatio(TYPE_PROPERTY, 0);
        table.setColumnExpandRatio(PATH_PROPERTY, 1);
        table.setColumnExpandRatio(PAGES_PROPERTY, 1);
        table.setSizeFull();

        table.addItemClickListener(e -> {
            if (e.isDoubleClick()) {
                Item clickedItem = e.getItem();
                Boolean isPage = (Boolean) ((Label) clickedItem.getItemProperty(TYPE_PROPERTY).getValue()).getData();
                String appName = isPage ? "pages" : "assets";
                String nodePath = (String) clickedItem.getItemProperty(PATH_PROPERTY).getValue();
                DetailLocation targetLocation = new DetailLocation(appName, "detail", DetailView.ViewType.EDIT, nodePath, "");
                locationController.goTo(targetLocation);
            }
        });

        Sets.newHashSet(TYPE_PROPERTY, PATH_PROPERTY, PAGES_PROPERTY).stream().forEach(pid -> {
            table.setColumnHeader(pid, i18n.translate("pages.dependencies.headers." + pid));
        });

        checkbox.addValueChangeListener(e -> update());

        toolbar.setWidth(100, Unit.PERCENTAGE);
        toolbar.addComponent(checkbox);

        layout.addComponent(toolbar);
        layout.setExpandRatio(toolbar, 0);
        layout.addComponent(table);
        layout.setExpandRatio(table, 1);
    }

    public void update() {
        Map<NodeHolder, Set<Node>> dependencies;

        try {
            dependencies = contentDependencyService.retrieveDependentResources(getNodePath(), showDependenciesOfSubpages());
        } catch (RepositoryException e) {
            return;
        }

        table.removeAllItems();

        for (NodeHolder node : dependencies.keySet()) {
            try {
                Object newItemId = table.addItem();
                Item newRow = table.getItem(newItemId);
                Label label = new Label();
                label.setData(new Boolean(node.isPage()));
                label.addStyleName(getIcon(node));
                newRow.getItemProperty(TYPE_PROPERTY).setValue(label);

                newRow.getItemProperty(PATH_PROPERTY).setValue(node.toString());

                Set<String> pageNames = Sets.newHashSet();

                for (Node page : dependencies.get(node)) {
                    pageNames.add(page.getName());
                }

                newRow.getItemProperty(PAGES_PROPERTY).setValue(Joiner.on(", ").join(pageNames));
            } catch (UnsupportedOperationException | RepositoryException e) {
                e.printStackTrace();
            }
        }
    }

    private boolean showDependenciesOfSubpages() {
        return checkbox.getValue();
    }

    private String getIcon(NodeHolder node) throws RepositoryException {
        if (node.isPage()) {
            return "icon-file-webpage";
        } else {
            return "icon-assets-app";
        }
    }

    @Override
    public Component asVaadinComponent() {
        return layout;
    }

    public String getNodePath() {
        return nodePath;
    }

    public void setNodePath(String nodePath) {
        this.nodePath = nodePath;
    }
}
