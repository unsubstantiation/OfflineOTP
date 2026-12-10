package com.fairuniversal.offlineotp.ui.portable

/**
 * The one grouping rule every secondary page draws: [body]'s sections, in the contract's order, with
 * this page's rows in inventory order, and empty sections dropped. The host supplies the rows it can
 * dispatch (already labelled) keyed by the shared key; the sections decide what the page shows and
 * in what order, so a page cannot drift between builds.
 */
fun sharedPageGroups(
    body: VaultPageBody,
    items: Map<String, PortableToolItem>,
    sectionTitle: (String) -> String
): List<PortableToolGroup> =
    body.sections.mapNotNull { section ->
        val members = body.rows().filter { it.section == section }.mapNotNull { items[it.key] }
        if (members.isEmpty()) null else PortableToolGroup(sectionTitle(section), members)
    }
