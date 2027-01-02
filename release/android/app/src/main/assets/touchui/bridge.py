# SPDX-License-Identifier: GPL-2.0-or-later
"""Runs the commands of the Android touch UI (TouchUi.java) inside Blender.

The activity drops one file per button press into a queue directory in app-private storage.
Only the names listed in COMMANDS are run; file contents are never evaluated.
"""

import os
import sys

import bpy

HOME = os.path.dirname(os.path.abspath(__file__))
QUEUE = os.path.join(HOME, "queue")
SCALE_FILE = os.path.join(HOME, "ui_scale")


def view3d():
    """Context override for the largest 3D viewport, or None."""
    window = bpy.context.window_manager.windows[0]
    areas = [a for a in window.screen.areas if a.type == 'VIEW_3D']
    if not areas:
        return None
    area = max(areas, key=lambda a: a.width * a.height)
    region = next(r for r in area.regions if r.type == 'WINDOW')
    return {"window": window, "screen": window.screen, "area": area, "region": region}


def run(op, invoke=False, **kwargs):
    override = view3d()
    if override is None:
        window = bpy.context.window_manager.windows[0]
        override = {"window": window, "screen": window.screen}
    with bpy.context.temp_override(**override):
        if op.poll():
            if invoke:
                op('INVOKE_DEFAULT', **kwargs)
            else:
                op(**kwargs)


TOUCH = "Touch"
# The activity runs one command per file; this remembers which layout the user chose.
state = {"touch": True, "classic": None, "settled": False, "pending": False}


def trim_touch_screen():
    """Closes one area per call until only the 3D viewport is left; the screen updates in between."""
    window = bpy.context.window_manager.windows[0]
    if window.workspace.name != TOUCH:
        return None
    others = [a for a in window.screen.areas if a.type != 'VIEW_3D']
    if others and len(window.screen.areas) > 1:
        with bpy.context.temp_override(window=window, area=min(others, key=lambda a: a.width * a.height)):
            if 'FINISHED' in bpy.ops.screen.area_close():
                state["settled"] = False
                return 0.5
    if not state["settled"]:
        # Hiding bars before the screen has redrawn after closing an area crashes Blender.
        state["settled"] = True
        return 2.0
    for area in window.screen.areas:
        if area.type == 'VIEW_3D':
            space = area.spaces.active
            space.show_region_header = False
            space.show_region_tool_header = False
            space.show_region_toolbar = False
            space.show_region_ui = False
    return None


def show_touch_workspace():
    window = bpy.context.window_manager.windows[0]
    # "pending": a copy exists but is not named yet; a second press must not make another.
    if window.workspace.name == TOUCH or state["pending"]:
        return
    state["settled"] = False
    state["classic"] = window.workspace.name
    if TOUCH in bpy.data.workspaces:
        window.workspace = bpy.data.workspaces[TOUCH]
    else:
        before = set(bpy.data.workspaces.keys())
        with bpy.context.temp_override(window=window):
            bpy.ops.workspace.duplicate()
        state["pending"] = True
        # The copy only becomes active on the next tick, so name it there.
        bpy.app.timers.register(lambda: name_new_workspace(before), first_interval=0.1)
        return
    bpy.app.timers.register(trim_touch_screen, first_interval=0.2)


def name_new_workspace(before):
    state["pending"] = False
    for workspace in bpy.data.workspaces:
        if workspace.name not in before:
            workspace.name = TOUCH
            bpy.context.window_manager.windows[0].workspace = workspace
            bpy.app.timers.register(trim_touch_screen, first_interval=0.2)
    return None


def touch_layout():
    """One 3D viewport without Blender's own bars; the Android buttons replace them."""
    state["touch"] = True
    show_touch_workspace()


def classic_layout():
    state["touch"] = False
    window = bpy.context.window_manager.windows[0]
    if window.workspace.name != TOUCH:
        return
    names = [w.name for w in bpy.data.workspaces if w.name != TOUCH]
    name = state["classic"] if state["classic"] in names else ("Layout" if "Layout" in names else names[0])
    window.workspace = bpy.data.workspaces[name]


@bpy.app.handlers.persistent
def after_load(_):
    """An opened file brings its own workspaces."""
    state["pending"] = False
    if state["touch"]:
        bpy.app.timers.register(lambda: show_touch_workspace(), first_interval=0.5)


def tool(name):
    run(bpy.ops.wm.tool_set_by_id, name=name)


def edit_tool(name):
    obj = bpy.context.view_layer.objects.active
    if obj is None or obj.type != 'MESH':
        return
    if obj.mode != 'EDIT':
        run(bpy.ops.object.mode_set, mode='EDIT')
    tool(name)


def select_all():
    obj = bpy.context.view_layer.objects.active
    if obj is not None and obj.mode == 'EDIT' and obj.type == 'MESH':
        run(bpy.ops.mesh.select_all, action='TOGGLE')
    else:
        run(bpy.ops.object.select_all, action='TOGGLE')


def delete():
    obj = bpy.context.view_layer.objects.active
    if obj is not None and obj.mode == 'EDIT' and obj.type == 'MESH':
        run(bpy.ops.wm.call_menu, invoke=True, name='VIEW3D_MT_edit_mesh_delete')
    else:
        run(bpy.ops.object.delete, invoke=False)


def duplicate():
    obj = bpy.context.view_layer.objects.active
    if obj is not None and obj.mode == 'EDIT' and obj.type == 'MESH':
        run(bpy.ops.mesh.duplicate_move, invoke=True)
    else:
        run(bpy.ops.object.duplicate_move, invoke=True)


def shading():
    override = view3d()
    if override:
        s = override["area"].spaces.active.shading
        order = ['SOLID', 'MATERIAL', 'RENDERED', 'WIREFRAME']
        s.type = order[(order.index(s.type) + 1) % len(order)]


def set_scale(value):
    value = max(0.6, min(2.0, round(value, 2)))
    bpy.context.preferences.view.ui_scale = value
    with open(SCALE_FILE, "w") as f:
        f.write(str(value))


def view_axis(axis):
    return lambda: run(bpy.ops.view3d.view_axis, type=axis)


def add(op_name):
    return lambda: run(getattr(bpy.ops.mesh, op_name))


def add_object(op, **kwargs):
    return lambda: run(getattr(bpy.ops.object, op), **kwargs)


def select_mode(kind):
    def command():
        edit_tool("builtin.select_box")
        run(bpy.ops.mesh.select_mode, type=kind)
    return command


COMMANDS = {
    "touch_layout": touch_layout,
    "classic_layout": classic_layout,
    "tool_select": lambda: tool("builtin.select_box"),
    "tool_cursor": lambda: tool("builtin.cursor"),
    "tool_move": lambda: tool("builtin.move"),
    "tool_rotate": lambda: tool("builtin.rotate"),
    "tool_scale": lambda: tool("builtin.scale"),
    "undo": lambda: run(bpy.ops.ed.undo),
    "redo": lambda: run(bpy.ops.ed.redo),
    "mode": lambda: run(bpy.ops.object.mode_set, mode='OBJECT' if bpy.context.view_layer.objects.active
                        and bpy.context.view_layer.objects.active.mode != 'OBJECT' else 'EDIT'),
    "sculpt": lambda: run(bpy.ops.object.mode_set, mode='SCULPT'),
    "select_all": select_all,
    "delete": delete,
    "duplicate": duplicate,
    "view_front": view_axis('FRONT'),
    "view_right": view_axis('RIGHT'),
    "view_top": view_axis('TOP'),
    "view_camera": lambda: run(bpy.ops.view3d.view_camera),
    "view_persp": lambda: run(bpy.ops.view3d.view_persportho),
    "view_focus": lambda: run(bpy.ops.view3d.view_selected),
    "shading": shading,
    "play": lambda: run(bpy.ops.screen.animation_play),
    "keyframe": lambda: run(bpy.ops.anim.keyframe_insert_menu, invoke=True),
    "vert": select_mode('VERT'),
    "edge": select_mode('EDGE'),
    "face": select_mode('FACE'),
    "extrude": lambda: edit_tool("builtin.extrude_region"),
    "inset": lambda: edit_tool("builtin.inset_faces"),
    "bevel": lambda: edit_tool("builtin.bevel"),
    "loop_cut": lambda: edit_tool("builtin.loop_cut"),
    "knife": lambda: edit_tool("builtin.knife"),
    "add_cube": add("primitive_cube_add"),
    "add_sphere": add("primitive_uv_sphere_add"),
    "add_cylinder": add("primitive_cylinder_add"),
    "add_plane": add("primitive_plane_add"),
    "add_cone": add("primitive_cone_add"),
    "add_torus": add("primitive_torus_add"),
    "add_monkey": add("primitive_monkey_add"),
    "add_light": add_object("light_add", type='POINT'),
    "add_camera": add_object("camera_add"),
    "add_empty": add_object("empty_add"),
    "add_more": lambda: run(bpy.ops.wm.call_menu, invoke=True, name='VIEW3D_MT_add'),
    "file_new": lambda: run(bpy.ops.wm.read_homefile, invoke=True),
    "file_open": lambda: run(bpy.ops.wm.open_mainfile, invoke=True),
    "file_save": lambda: run(bpy.ops.wm.save_mainfile, invoke=True),
    "file_save_as": lambda: run(bpy.ops.wm.save_as_mainfile, invoke=True),
    "render": lambda: run(bpy.ops.render.render, invoke=True),
    "preferences": lambda: run(bpy.ops.screen.userpref_show, invoke=True),
    "search": lambda: run(bpy.ops.wm.search_menu, invoke=True),
    "size_down": lambda: set_scale(bpy.context.preferences.view.ui_scale - 0.1),
    "size_up": lambda: set_scale(bpy.context.preferences.view.ui_scale + 0.1),
}


def process_queue():
    try:
        names = sorted(n for n in os.listdir(QUEUE) if n.endswith(".cmd"))
    except FileNotFoundError:
        names = []
    for name in names:
        path = os.path.join(QUEUE, name)
        try:
            with open(path) as f:
                command = f.read().strip()
            os.remove(path)
            action = COMMANDS.get(command)
            if action:
                action()
        except Exception as ex:
            # A button that does not apply right now must not stop the queue.
            print("touchui:", name, ex, file=sys.stderr)
    return 0.05


def start():
    bpy.context.preferences.view.show_splash = False
    try:
        with open(SCALE_FILE) as f:
            set_scale(float(f.read()))
    except (OSError, ValueError):
        pass
    touch_layout()
    bpy.app.timers.register(process_queue, persistent=True)
    bpy.app.handlers.load_post.append(after_load)
    return None


os.makedirs(QUEUE, exist_ok=True)
# The window and its areas are not ready while --python runs.
bpy.app.timers.register(start, first_interval=2.0, persistent=True)
