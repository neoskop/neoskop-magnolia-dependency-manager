package de.neoskop.magnolia.dependencymanager.presenter;

import com.google.common.collect.Lists;
import de.neoskop.magnolia.dependencymanager.services.AssetHolder;
import de.neoskop.magnolia.dependencymanager.services.ContentDependencyService;
import de.neoskop.magnolia.dependencymanager.views.OrphanedAssetsView;
import info.magnolia.cms.beans.config.MIMEMapping;
import info.magnolia.dam.api.Asset;
import info.magnolia.dam.api.AssetProviderRegistry;
import info.magnolia.dam.api.ItemKey;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.lang.StringUtils;

import javax.inject.Inject;
import javax.jcr.RepositoryException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public class OrphanedAssetsPresenter implements OrphanedAssetsView.Listener {
    private OrphanedAssetsView view;
    private ContentDependencyService contentDependencyService;
    private Set<ItemKey> selectedAssetUuids;
    private String filter;
    private AssetProviderRegistry assetProviderRegistry;

    @Inject
    public OrphanedAssetsPresenter(OrphanedAssetsView view, ContentDependencyService contentDependencyService,
                                   AssetProviderRegistry assetProviderRegistry) {
        this.view = view;
        this.contentDependencyService = contentDependencyService;
        this.assetProviderRegistry = assetProviderRegistry;
    }

    public OrphanedAssetsView start() {
        view.setListener(this);
        refresh();
        return view;
    }

    private void refresh() {
        List<Asset> orphanedAssets = Lists.newArrayList();

        try {
            Set<AssetHolder> holders = contentDependencyService.retrieveOrphanedAssets(filter);
            orphanedAssets.addAll(holders.stream().map(h -> h.getAsset()).collect(Collectors.toList()));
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
    public void onDelete() {
        try {
            contentDependencyService.removeAssets(selectedAssetUuids);
            refresh();
        } catch (RepositoryException e) {
            e.printStackTrace();
        }
    }

    @Override
    public void onRefresh() {
        refresh();
    }

    @Override
    public String getIcon(ItemKey itemKey) {
        Asset asset = assetProviderRegistry.getProviderFor(itemKey).getAsset(itemKey);
        String mimeType = asset.getMimeType();
        String extension = FilenameUtils.getExtension(asset.getFileName());

        if (StringUtils.isBlank(mimeType)) {
            mimeType = MIMEMapping.getMIMEType(extension);
        }

        if (StringUtils.isBlank(mimeType)) {
            return MIMEMapping.DEFAULT_ICON_STYLE;
        }

        return MIMEMapping.getMIMETypeIconStyle(mimeType);
    }

    @Override
    public void onSearch(String filter) {
        this.filter = filter;
        refresh();
    }
}
