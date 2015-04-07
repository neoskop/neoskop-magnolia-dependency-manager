package de.neoskop.magnolia.dependencymanager.actions;

import com.mycila.inject.internal.guava.collect.Sets;
import com.vaadin.data.Item;
import de.neoskop.magnolia.dependencymanager.services.ContentDependencyService;
import de.neoskop.magnolia.dependencymanager.services.NodeHolder;
import info.magnolia.context.MgnlContext;
import info.magnolia.i18nsystem.SimpleTranslator;
import info.magnolia.repository.RepositoryConstants;
import info.magnolia.ui.api.action.ActionExecutor;
import info.magnolia.ui.api.context.UiContext;
import info.magnolia.ui.framework.action.ConfirmationAction;
import info.magnolia.ui.framework.action.ConfirmationActionDefinition;
import info.magnolia.ui.vaadin.integration.contentconnector.ContentConnector;
import info.magnolia.ui.vaadin.integration.contentconnector.JcrContentConnector;

import javax.inject.Inject;
import javax.jcr.Node;
import javax.jcr.Session;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class ConfirmationWithDependenciesAction extends ConfirmationAction {

	private JcrContentConnector contentConnector;
	private ContentDependencyService contentDependencyService;
	private SimpleTranslator i18n;
	private List<? extends Item> items;

	public ConfirmationWithDependenciesAction(ConfirmationActionDefinition definition, Item item, UiContext uiContext, ActionExecutor actionExecutor, SimpleTranslator i18n, ContentConnector contentConnector, ContentDependencyService contentDependencyService) {
		super(definition, item, uiContext, actionExecutor, i18n, contentConnector);
		this.contentDependencyService = contentDependencyService;
		this.contentConnector = (JcrContentConnector) contentConnector;
	}

	@Inject
	public ConfirmationWithDependenciesAction(ConfirmationActionDefinition definition, List<? extends Item> items, UiContext uiContext, ActionExecutor actionExecutor, SimpleTranslator i18n, ContentConnector contentConnector, ContentDependencyService contentDependencyService) {
		super(definition, items, uiContext, actionExecutor, i18n, contentConnector);
		this.items = items;
		this.i18n = i18n;
		this.contentDependencyService = contentDependencyService;
		this.contentConnector = (JcrContentConnector) contentConnector;
	}

	@Override
	protected String getConfirmationMessage() throws Exception {
		String confirmationMessage = super.getConfirmationMessage();
		Set<NodeHolder> dependentPages = Sets.newHashSet();

		for (Item item : items) {
			Object itemId = contentConnector.getItemId(item);
			String path = contentConnector.getItemUrlFragment(itemId);
			Session session = MgnlContext.getInstance().getJCRSession(RepositoryConstants.WEBSITE);
			Node node = session.getNode(path);
			Set<NodeHolder> dependentPagesMap = contentDependencyService.retrieveDependentPages(node);
			dependentPages.addAll(dependentPagesMap);
		}

		if (!dependentPages.isEmpty()) {
			confirmationMessage += " " + i18n.translate("pages.browser.actions.confirmDeletion.depedenciesExist", dependentPages.size());
			confirmationMessage += "<ul>";
			confirmationMessage +=	String.join("\n", dependentPages.stream().map(a -> {
				return "<li><pre>" + a.getPath() + "</pre></li>";
			}).collect(Collectors.toList()));
			confirmationMessage += "</ul>";
		}

		return confirmationMessage;
	}

}
