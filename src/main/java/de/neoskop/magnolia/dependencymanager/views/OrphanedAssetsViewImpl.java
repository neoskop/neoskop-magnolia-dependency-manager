package de.neoskop.magnolia.dependencymanager.views;

import com.vaadin.data.Item;
import com.vaadin.data.Property;
import com.vaadin.data.Property.ValueChangeEvent;
import com.vaadin.data.Property.ValueChangeListener;
import com.vaadin.server.Page;
import com.vaadin.server.Page.Styles;
import com.vaadin.server.Sizeable.Unit;
import com.vaadin.ui.*;
import com.vaadin.ui.Button.ClickEvent;
import info.magnolia.dam.api.Asset;
import info.magnolia.dam.api.ItemKey;
import info.magnolia.i18nsystem.SimpleTranslator;
import info.magnolia.ui.vaadin.actionbar.Actionbar;
import info.magnolia.ui.vaadin.actionbar.Actionbar.ActionTriggerEvent;
import info.magnolia.ui.vaadin.actionbar.Actionbar.ActionTriggerListener;
import info.magnolia.ui.vaadin.grid.MagnoliaTable;
import info.magnolia.ui.vaadin.gwt.client.actionbar.shared.ActionbarItem;
import info.magnolia.ui.vaadin.icon.Icon;

import javax.inject.Inject;
import java.io.Serializable;
import java.util.*;
import java.util.stream.Collectors;

public class OrphanedAssetsViewImpl implements OrphanedAssetsView, Serializable {
    private static final long serialVersionUID = 1959126258247933086L;
    private static final String PATH_PROPERTY = "path";
    private static final String ASSET_NAME_PROPERTY = "assetname";
    private static final String LAST_MODIFICATION_PROPERTY = "lastmod";
    private final CssLayout searchBox = new CssLayout();
    private Listener listener;
    private HorizontalLayout layout = new HorizontalLayout();
    private Table table = new MagnoliaTable();
    private SimpleTranslator i18n;
    private Actionbar actionBar = new Actionbar();
    private CssLayout actionBarWrapper = new CssLayout();
    private VerticalLayout workbench = new VerticalLayout();
    private TextField searchField;
    private Button clearSearchBoxButton;
    private Icon searchIcon;
    private Icon searchArrow;
    private CssLayout toolBar = new CssLayout();

    @Inject
    public OrphanedAssetsViewImpl(SimpleTranslator i18n) {
        this.i18n = i18n;

        table.addContainerProperty(ASSET_NAME_PROPERTY, String.class, null);
        table.setColumnExpandRatio(ASSET_NAME_PROPERTY, 1);
        table.setColumnHeader(ASSET_NAME_PROPERTY, i18n.translate("orphanedassets.app.headers.assetname"));

        table.addContainerProperty(PATH_PROPERTY, Label.class, null);
        table.setColumnExpandRatio(PATH_PROPERTY, 1);
        table.setColumnHeader(PATH_PROPERTY, i18n.translate("orphanedassets.app.headers.path"));

        table.addContainerProperty(LAST_MODIFICATION_PROPERTY, Date.class, null);
        table.setColumnExpandRatio(LAST_MODIFICATION_PROPERTY, 1);
        table.setColumnHeader(LAST_MODIFICATION_PROPERTY, i18n.translate("orphanedassets.app.headers.lastmod"));

        table.setSortContainerPropertyId(PATH_PROPERTY);
        table.setSortAscending(true);

        table.setSizeFull();
        table.setImmediate(true);
        table.setSelectable(true);
        table.setMultiSelect(true);
        table.setNullSelectionAllowed(true);

        table.setCellStyleGenerator(new Table.CellStyleGenerator() {
            @Override
            public String getStyle(Table source, Object itemId, Object propertyId) {
                if (propertyId == null && itemId != null) {
                    final Item item = source.getContainerDataSource().getItem(itemId);
                    final ItemKey itemKey = (ItemKey) ((Label) item.getItemProperty(PATH_PROPERTY).getValue()).getData();

                    if (item != null) {
                        return listener.getIcon(itemKey);
                    }
                }
                return null;
            }
        });

        clearSearchBoxButton = new Button();
        clearSearchBoxButton.setStyleName("m-closebutton");
        clearSearchBoxButton.addStyleName("icon-delete-search");
        clearSearchBoxButton.addStyleName("searchbox-clearbutton");
        clearSearchBoxButton.addClickListener(new Button.ClickListener() {

            @Override
            public void buttonClick(ClickEvent event) {
                searchField.setValue("");
            }
        });

        searchIcon = new Icon("search");
        searchIcon.addStyleName("searchbox-icon");

        searchArrow = new Icon("arrow2_s");
        searchArrow.addStyleName("searchbox-arrow");

        searchField = buildSearchField();

        searchBox.setVisible(true);
        searchBox.addComponent(searchField);
        searchBox.addComponent(clearSearchBoxButton);
        searchBox.addComponent(searchIcon);
        searchBox.addComponent(searchArrow);
        searchBox.setStyleName("searchbox");

        toolBar.addStyleName("toolbar");
        toolBar.setWidth(100, Unit.PERCENTAGE);
        toolBar.addComponent(searchBox);

        workbench.addComponent(toolBar);
        workbench.setExpandRatio(toolBar, 0);
        workbench.addComponent(table);
        workbench.setExpandRatio(table, 1);
        workbench.setHeight("100%");
        workbench.addStyleName("workbench");

        actionBar.addSection("main", i18n.translate("orphanedassets.app.actionBarSections.main"));
        actionBar.addAction(new ActionbarItem("refresh", i18n.translate("orphanedassets.app.actions.refresh"), "icon-rotate-image-cw", "main"), "main");
        actionBar.addAction(new ActionbarItem("remove", i18n.translate("orphanedassets.app.actions.remove"), "icon-delete", "remove"), "main");
        actionBar.addAction(new ActionbarItem("removeAndPublish", i18n.translate("orphanedassets.app.actions.removeAndPublish"), "icon-delete", "remove"), "main");
        actionBar.setActionEnabled("remove", false);
        actionBar.setActionEnabled("removeAndPublish", false);

        actionBarWrapper.setHeight(100, Unit.PERCENTAGE);
        actionBarWrapper.addStyleName("actionbar");
        actionBarWrapper.addComponent(actionBar);

        layout.addStyleName("browser");
        layout.setSizeFull();
        layout.setMargin(false);
        layout.setSpacing(true);
        layout.setImmediate(true);
        layout.addComponent(workbench);
        layout.setExpandRatio(workbench, 1);

        layout.addComponent(actionBarWrapper);
        layout.setExpandRatio(actionBarWrapper, 0);

        addStyles();
        bindHandlers();

    }

    private TextField buildSearchField() {
        final TextField field = new TextField();
        field.setInputPrompt(i18n.translate("toolbar.search.prompt"));
        field.setSizeUndefined();
        field.addStyleName("searchfield");
        field.setImmediate(true);
        field.addValueChangeListener(new ValueChangeListener() {
            @Override
            public void valueChange(ValueChangeEvent event) {
                listener.onSearch(field.getValue());
            }
        });
        return field;
    }

    private void addStyles() {
        Styles styles = Page.getCurrent().getStyles();
        styles.add(".workbench { padding: 20px 0 40px 40px; }");
    }

    private void bindHandlers() {
        table.addValueChangeListener(new Property.ValueChangeListener() {
            @Override
            public void valueChange(ValueChangeEvent event) {
                Object value = event.getProperty().getValue();

                if (listener != null) {
                    Set<Object> items;

                    if (value instanceof Set) {
                        items = (Set) value;
                    } else if (value == null) {
                        items = Collections.emptySet();
                    } else {
                        items = new LinkedHashSet<Object>();
                        items.add(value);
                    }

                    Set<ItemKey> assetKeys = items
                            .stream()
                            .map(i -> (ItemKey) ((Label) table.getItem(i).getItemProperty(PATH_PROPERTY).getValue())
                                    .getData()).collect(Collectors.toSet());
                    listener.onItemSelection(assetKeys);
                    actionBar.setActionEnabled("remove", !items.isEmpty());
                    actionBar.setActionEnabled("removeAndPublish", !items.isEmpty());
                }
            }
        });

        actionBar.addActionTriggerListener(new ActionTriggerListener() {
            @Override
            public void actionTrigger(ActionTriggerEvent event) {
                switch (event.getActionName()) {
                    case "main:refresh":
                        listener.onRefresh();
                        break;

                    case "main:removeAndPublish":
                        listener.onDelete();
                        break;

                    case "main:remove":
                        listener.onMarkDelete();
                        break;
                }
            }
        });
    }

    @Override
    public Component asVaadinComponent() {
        return layout;
    }

    @Override
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    public void refresh(List<Asset> retrieveOrphanedAssets) {
        table.removeAllItems();

        retrieveOrphanedAssets.stream().forEach(a -> {
            Object newItemId = table.addItem();
            Item newRow = table.getItem(newItemId);
            Label newLabel = new Label(a.getPath());
            newLabel.setData(a.getItemKey());
            newRow.getItemProperty(PATH_PROPERTY).setValue(newLabel);
            newRow.getItemProperty(ASSET_NAME_PROPERTY).setValue(a.getName());
            newRow.getItemProperty(LAST_MODIFICATION_PROPERTY).setValue(a.getLastModified().getTime());
        });
    }

}
