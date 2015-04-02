package de.neoskop.magnolia.dependencymanager.subapps;

import de.neoskop.magnolia.dependencymanager.services.ContentDependencyService;
import de.neoskop.magnolia.dependencymanager.views.DependentAssetsView;
import info.magnolia.context.MgnlContext;
import info.magnolia.event.EventBus;
import info.magnolia.i18nsystem.SimpleTranslator;
import info.magnolia.repository.RepositoryConstants;
import info.magnolia.ui.api.app.SubAppContext;
import info.magnolia.ui.api.event.AdmincentralEventBus;
import info.magnolia.ui.api.event.ContentChangedEvent;
import info.magnolia.ui.api.location.Location;
import info.magnolia.ui.api.location.LocationController;
import info.magnolia.ui.contentapp.detail.DetailLocation;
import info.magnolia.ui.framework.app.BaseSubApp;
import info.magnolia.ui.vaadin.integration.contentconnector.ContentConnector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.inject.Inject;
import javax.inject.Named;
import javax.jcr.Node;
import javax.jcr.RepositoryException;
import javax.jcr.Session;

public class DependantAssetsSubApp extends BaseSubApp<DependentAssetsView> {
    private static final Logger log = LoggerFactory.getLogger(DependantAssetsSubApp.class);
    private SimpleTranslator i18n;
    private Node node;
    private EventBus adminCentralEventBus;
    private ContentConnector contentConnector;
    private String caption;

    @Inject
    public DependantAssetsSubApp(SubAppContext subAppContext, ContentDependencyService contentDependencyService, SimpleTranslator i18n, @Named(AdmincentralEventBus.NAME) EventBus adminCentralEventBus, ContentConnector contentConnector, LocationController locationController) {
        super(subAppContext, new DependentAssetsView(i18n, contentDependencyService, locationController));
        this.i18n = i18n;
        this.adminCentralEventBus = adminCentralEventBus;
        this.contentConnector = contentConnector;
        bindHandlers();
    }

    @Override
    public String getCaption() {
        return caption;
    }

    public void setCaption(String nodeName) {
        caption = i18n.translate("pages.dependencies.label", nodeName);
    }

    @Override
    public DependentAssetsView start(Location location) {
        super.start(location);
        updateContent(location);
        return getView();
    }

    @Override
    public void locationChanged(Location location) {
        updateContent(location);
    }

    @Override
    public DetailLocation getCurrentLocation() {
        return DetailLocation.wrap(super.getCurrentLocation());
    }

    @Override
    public boolean supportsLocation(Location location) {
        DetailLocation detailLocation = DetailLocation.wrap(location);
        DetailLocation currentDetailLocation = DetailLocation.wrap(getCurrentLocation());
        return currentDetailLocation.getNodePath().equals(detailLocation.getNodePath());
    }

    private void updateContent(Location location) {
        DetailLocation detailLocation = DetailLocation.wrap(location);

        try {
            Session session = MgnlContext.getInstance().getJCRSession(RepositoryConstants.WEBSITE);
            node = session.getNode(detailLocation.getNodePath());
            DependentAssetsView view = getView();
            view.setNodePath(detailLocation.getNodePath());
            view.update();
            setCaption(node.getName());
        } catch (RepositoryException e) {
            getSubAppContext().close();
        }
    }

    private void bindHandlers() {
        adminCentralEventBus.addHandler(ContentChangedEvent.class, new ContentChangedEvent.Handler() {

            @Override
            public void onContentChanged(ContentChangedEvent event) {

                if (contentConnector.canHandleItem(event.getItemId())) {
                    // Check if the node still exist
                    try {
                        String currentNodePath = getCurrentLocation().getNodePath();
                        if (!MgnlContext.getJCRSession(RepositoryConstants.WEBSITE).nodeExists(currentNodePath)) {
                            getSubAppContext().close();
                        }
                    } catch (RepositoryException e) {
                        log.warn("Could not determine if currently edited page exists", e);
                    }
                }
            }
        });
    }
}
