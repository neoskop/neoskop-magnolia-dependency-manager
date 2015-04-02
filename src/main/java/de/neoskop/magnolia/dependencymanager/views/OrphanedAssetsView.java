package de.neoskop.magnolia.dependencymanager.views;


import info.magnolia.dam.api.Asset;
import info.magnolia.dam.api.ItemKey;
import info.magnolia.ui.api.view.View;

import java.util.List;
import java.util.Set;

public interface OrphanedAssetsView extends View {

    public void setListener(Listener listener);

    public void refresh(List<Asset> retrieveOrphanedAssets);

    interface Listener {
        public void onDelete();

        public void onItemSelection(Set<ItemKey> assetUuids);

        public void onRefresh();

        public String getIcon(ItemKey itemKey);

        public void onSearch(String value);
    }
}
