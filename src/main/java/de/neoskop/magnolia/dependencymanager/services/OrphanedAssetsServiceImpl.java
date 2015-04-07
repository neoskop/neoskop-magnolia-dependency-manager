package de.neoskop.magnolia.dependencymanager.services;

import com.google.common.collect.Sets;
import de.neoskop.magnolia.dependencymanager.util.AssetHolder;
import info.magnolia.cms.util.QueryUtil;
import info.magnolia.dam.api.AssetProviderRegistry;
import info.magnolia.dam.jcr.DamConstants;
import info.magnolia.dam.jcr.JcrAsset;
import info.magnolia.dam.jcr.JcrAssetProvider;
import info.magnolia.repository.RepositoryConstants;
import org.apache.commons.lang3.StringUtils;

import javax.inject.Inject;
import javax.jcr.Node;
import javax.jcr.NodeIterator;
import javax.jcr.RepositoryException;
import java.util.Iterator;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Created by caffeine on 07.04.15.
 */
public class OrphanedAssetsServiceImpl implements OrphanedAssetsService {
	private final AssetProviderRegistry assetProviderRegistry;

	@Inject
	public OrphanedAssetsServiceImpl(AssetProviderRegistry assetProviderRegistry) {
		this.assetProviderRegistry = assetProviderRegistry;
	}

	@Override
	public Set<AssetHolder> retrieveOrphanedAssets(String filter) throws RepositoryException {
		Set<AssetHolder> assets = retrieveAllAssets();

		if (StringUtils.isNotBlank(filter)) {
			try {
				final Pattern filterPattern = Pattern.compile(".*" + filter + ".*", Pattern.CASE_INSENSITIVE);
				assets = assets.stream().filter(a -> filterPattern.matcher(a.getAsset().getPath()).matches()).collect(Collectors.toSet());
			} catch (PatternSyntaxException e) {
				return Sets.newHashSet();
			}
		}

		filterUsedAssets(assets);
		return assets;
	}

	private void filterUsedAssets(Set<AssetHolder> assets) throws RepositoryException {
		for (Iterator<AssetHolder> iterator = assets.iterator(); iterator.hasNext(); ) {
			AssetHolder asset = iterator.next();
			String uuid = asset.getAsset().getItemKey().getAssetId();
			String query = "SELECT * FROM [nt:base] AS node WHERE CONTAINS(node.*, '" + uuid + "')";
			NodeIterator nodes = QueryUtil.search(RepositoryConstants.WEBSITE, query, "JCR-SQL2", "nt:base");

			if (nodes.hasNext()) {
				iterator.remove();
			}
		}
	}

	private Set<AssetHolder> retrieveAllAssets() throws RepositoryException {
		Set<AssetHolder> result = new TreeSet<>();
		String query = "SELECT * FROM [mgnl:asset]";
		NodeIterator nodes = QueryUtil.search(DamConstants.WORKSPACE, query, "JCR-SQL2", "mgnl:asset");

		while (nodes.hasNext()) {
			Node node = nodes.nextNode();
			JcrAssetProvider assetProvider = (JcrAssetProvider) assetProviderRegistry.getProviderById("jcr");
			result.add(new AssetHolder(new JcrAsset(assetProvider, node)));
		}

		return result;
	}
}
