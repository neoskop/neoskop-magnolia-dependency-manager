package de.neoskop.magnolia.dependencymanager.views;

import de.neoskop.magnolia.dependencymanager.util.NodeHolder;
import info.magnolia.ui.api.view.View;

import javax.jcr.Node;
import java.util.Map;
import java.util.Set;


/**
 * Created by caffeine on 07.04.15.
 */
public interface DependenciesView extends View {
	void setListener(Listener listener);

	void refresh(Map<NodeHolder, Set<Node>> dependencies);

	void refresh(Set<NodeHolder> dependencies);

	void setNodePath(String nodePath);

	interface Listener {
		void onFilterSubitemsChange(boolean filterSubitems);

		void onEdit(NodeHolder node);
	}
}
