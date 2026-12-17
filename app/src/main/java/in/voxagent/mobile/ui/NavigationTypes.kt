package `in`.voxagent.mobile.ui

enum class Destination(val route: String, val title: String) {
    Home("agent", "Today"),
    Timeline("timeline", "Timeline"),
    Tasks("tasks", "Tasks"),
    Library("library", "Library"),
    Chat("chat", "Ask Vox"),
    Map("map", "Map"),
    Meetings("meetings", "Meetings"),
    Profile("profile", "Your account"),
    Connections("connections", "Connections"),
    Spaces("spaces", "Spaces"),
    Projects("projects", "Projects"),
    Pulse("pulse", "Pulse"),
    Updates("updates", "Updates");

    companion object {
        fun from(route: String) = entries.find { it.route == route } ?: Home
    }
}
