"""Legacy plugin compatibility adapter.

Wraps a plugin written against the old plugin SDK in a BasePlugin-compatible
facade so the current host can drive its lifecycle and settings.
"""
from __future__ import annotations

from base_plugin import BasePlugin
import plugin_settings


class LegacyPluginAdapter(BasePlugin):
    """Facade for a non-BasePlugin legacy plugin instance."""

    def __init__(self, original, plugin_id=""):
        super().__init__()
        self._original_plugin = original
        self.id = getattr(original, "id", None) or plugin_id
        for name in ("name", "version", "description", "author", "icon"):
            try:
                value = getattr(original, name)
            except Exception:
                value = None
            if value is not None:
                setattr(self, name, value)
        self._bridge_settings()

    def _bridge_settings(self):
        """Route settings helpers to this facade so legacy callbacks use one store."""
        for name in ("get_setting", "set_setting", "export_settings", "import_settings"):
            method = getattr(self, name, None)
            if method is None:
                continue
            try:
                setattr(self._original_plugin, name, method)
            except Exception:
                try:
                    setattr(type(self._original_plugin), name, method)
                except Exception:
                    pass

    def _forward(self, name, *args, **kwargs):
        method = getattr(self._original_plugin, name, None)
        if callable(method):
            return method(*args, **kwargs)
        return None

    def on_plugin_load(self):
        self._bridge_settings()
        return self._forward("on_plugin_load")

    def on_plugin_unload(self):
        return self._forward("on_plugin_unload")

    def enable(self):
        self._bridge_settings()
        return self._forward("enable")

    def disable(self):
        return self._forward("disable")

    def create_settings(self):
        self._bridge_settings()
        return self._forward("create_settings")

    def __getattr__(self, name):
        if name.startswith("_"):
            raise AttributeError(name)
        return getattr(self._original_plugin, name)


def is_modern(instance):
    return isinstance(instance, BasePlugin)


def find_legacy_class(module):
    """Find a plugin class that does not inherit BasePlugin (legacy SDK)."""
    import inspect

    module_name = getattr(module, "__name__", None)
    candidates = []
    for name, obj in inspect.getmembers(module, inspect.isclass):
        if module_name is not None and getattr(obj, "__module__", None) != module_name:
            continue
        if any(callable(getattr(obj, attr, None)) for attr in
               ("on_plugin_load", "create_settings", "on_plugin_unload")):
            candidates.append((name, obj))
    candidates.sort(key=lambda item: item[0])
    return candidates[0][1] if candidates else None


def wrap(instance, plugin_id=""):
    if is_modern(instance):
        return instance
    return LegacyPluginAdapter(instance, plugin_id)
