package de.neoskop.magnolia.dependencymanager.presenter;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import javax.inject.Inject;
import javax.jcr.Node;
import javax.jcr.RepositoryException;

import org.apache.commons.lang.StringUtils;

import com.google.common.collect.Lists;

import de.neoskop.magnolia.dependencymanager.services.OrphanedAssetsService;
import de.neoskop.magnolia.dependencymanager.util.AssetHolder;
import de.neoskop.magnolia.dependencymanager.views.OrphanedAssetsView;
import info.magnolia.cms.beans.config.MIMEMapping;
import info.magnolia.dam.api.Asset;
import info.magnolia.dam.api.AssetProvider.AssetNotFoundException;
import info.magnolia.dam.api.AssetProviderRegistry;
import info.magnolia.dam.api.ItemKey;
import info.magnolia.dam.jcr.JcrAsset;
import info.magnolia.jcr.util.NodeTypes;
import info.magnolia.ui.api.action.ActionExecutionException;
import info.magnolia.ui.api.action.ActionExecutor;
import info.magnolia.ui.api.location.LocationController;
import info.magnolia.ui.contentapp.detail.DetailLocation;
import info.magnolia.ui.contentapp.detail.DetailView;
import info.magnolia.ui.vaadin.integration.jcr.JcrNodeAdapter;

public class OrphanedAssetsPresenter implements OrphanedAssetsView.Listener {
	private final AssetProviderRegistry assetProviderRegistry;
	private final LocationController locationController;
	private final ActionExecutor actionExecutor;
	private OrphanedAssetsView view;
	private final OrphanedAssetsService orphanedAssetsService;
	private Set<ItemKey> selectedAssetUuids;
	private String filter;

	@Inject
	public OrphanedAssetsPresenter(OrphanedAssetsView view, OrphanedAssetsService orphanedAssetsService,
			AssetProviderRegistry assetProviderRegistry, LocationController locationController,
			ActionExecutor actionExecutor) {
		this.view = view;
		this.orphanedAssetsService = orphanedAssetsService;
		this.assetProviderRegistry = assetProviderRegistry;
		this.locationController = locationController;
		this.actionExecutor = actionExecutor;
	}

	public OrphanedAssetsView start() {
		view.setListener(this);
		refresh();
		return view;
	}

	private void refresh() {
		List<Asset> orphanedAssets = Lists.newArrayList();

		try {
			Set<AssetHolder> holders = orphanedAssetsService.retrieveOrphanedAssets(filter);
			orphanedAssets.addAll(holders.stream().map(AssetHolder::getAsset).collect(Collectors.toList()));
		} catch (RepositoryException e) {
			e.printStackTrace();
		}

		view.refresh(orphanedAssets);
	}

	@Override
	public void onItemSelection(Set<ItemKey> assetUuids) {
		selectedAssetUuids = assetUuids;
	}

	@Override
	public void onMarkDelete() {
		try {
			actionExecutor.execute("confirmDeletion", selectedAssetUuids.stream().map(ik -> {
				Asset asset = assetProviderRegistry.getProviderFor(ik).getAsset(ik);

				if (asset instanceof JcrAsset) {
					return new JcrNodeAdapter(((JcrAsset) asset).getNode());
				}

				return null;
			}).filter(n -> n != null).collect(Collectors.toList()));
		} catch (ActionExecutionException e) {
			e.printStackTrace();
		}
	}

	@Override
	public void onEdit() {
		if (selectedAssetUuids.size() != 1) {
			return;
		}

		ItemKey itemKey = selectedAssetUuids.iterator().next();
		Asset asset = assetProviderRegistry.getProviderFor(itemKey).getAsset(itemKey);
		locationController.goTo(new DetailLocation("assets", "detail", DetailView.ViewType.EDIT, asset.getPath(), ""));
	}

	@Override
	public void onRefresh() {
		refresh();
	}

	@Override
	public String getIcon(ItemKey itemKey) {
		try {
			Asset asset = assetProviderRegistry.getProviderFor(itemKey).getAsset(itemKey);
			String mimeType = asset.getMimeType();
			String icon = MIMEMapping.DEFAULT_ICON_STYLE;

			if (asset instanceof JcrAsset) {
				try {
					Node node = ((JcrAsset) asset).getNode();

					if (node.isNodeType(NodeTypes.Deleted.NAME)) {
						return "icon-trash";
					}

				} catch (RepositoryException e) {
					return icon;
				}
			}

			if (!StringUtils.isBlank(mimeType)) {
				icon = MIMEMapping.getMIMETypeIconStyle(mimeType);
			}

			return icon;
		} catch (AssetNotFoundException e) {
			return "icon-trash";
		}
	}

	@Override
	public void onSearch(String filter) {
		this.filter = filter;
		refresh();
	}
}
