function defaultPlacementForPoint(item, clientY) {
    const bounds = item.getBoundingClientRect();
    return clientY > bounds.top + bounds.height / 2 ? "after" : "before";
}

function defaultClearDropIndicators({ itemSelector, dropBeforeClass, dropAfterClass, root }) {
    root.querySelectorAll(`${itemSelector}.${dropBeforeClass}, ${itemSelector}.${dropAfterClass}`).forEach((element) => {
        element.classList.remove(dropBeforeClass, dropAfterClass);
    });
}

function defaultFindDropTarget({ itemSelector, placementForPoint, root }, clientX, clientY, draggedId) {
    const target = root.elementFromPoint(clientX, clientY)?.closest(itemSelector);
    if (!target) {
        return null;
    }

    const targetId = target.dataset.reorderId || "";
    if (!targetId || targetId === draggedId) {
        return null;
    }

    return {
        item: target,
        id: targetId,
        placement: placementForPoint(target, clientY)
    };
}

export function createVerticalReorderController({
    itemSelector,
    root = document,
    draggingClass = "dragging",
    dropBeforeClass = "drop-before",
    dropAfterClass = "drop-after",
    nativePointerTypes = ["mouse"],
    touchPointerTypes = ["touch", "pen"],
    autoScrollEdgeSize = 72,
    autoScrollStep = 18,
    placementForPoint = defaultPlacementForPoint,
    findDropTarget = null,
    clearDropIndicators = null
}) {
    let activeNativeDrag = null;
    let activeTouchDrag = null;

    const resolvedClearDropIndicators = () =>
        (clearDropIndicators || defaultClearDropIndicators)({
            itemSelector,
            dropBeforeClass,
            dropAfterClass,
            root
        });

    const resolvedFindDropTarget = (clientX, clientY, draggedId) =>
        (findDropTarget || defaultFindDropTarget)({
            itemSelector,
            placementForPoint,
            root
        }, clientX, clientY, draggedId);

    function setDragging(item, dragging) {
        item.classList.toggle(draggingClass, dragging);
    }

    function showDropTarget(target) {
        resolvedClearDropIndicators();
        if (!target) {
            return;
        }
        target.item.classList.toggle(dropBeforeClass, target.placement === "before");
        target.item.classList.toggle(dropAfterClass, target.placement === "after");
    }

    function clearTouchDrag() {
        if (!activeTouchDrag) {
            return;
        }
        setDragging(activeTouchDrag.item, false);
        resolvedClearDropIndicators();
        activeTouchDrag = null;
    }

    function updateTouchDragTarget(clientX, clientY) {
        if (!activeTouchDrag) {
            return;
        }

        activeTouchDrag.target = resolvedFindDropTarget(clientX, clientY, activeTouchDrag.id);
        showDropTarget(activeTouchDrag.target);
    }

    function maybeAutoScroll(clientY) {
        if (clientY < autoScrollEdgeSize) {
            window.scrollBy(0, -autoScrollStep);
            return;
        }
        if (clientY > window.innerHeight - autoScrollEdgeSize) {
            window.scrollBy(0, autoScrollStep);
        }
    }

    function bind({ item, handle, id, onMove }) {
        const itemId = String(id);
        let dragArmed = false;

        item.dataset.reorderId = itemId;
        item.draggable = true;

        handle.addEventListener("pointerdown", (event) => {
            if (touchPointerTypes.includes(event.pointerType)) {
                dragArmed = false;
                clearTouchDrag();
                handle.setPointerCapture(event.pointerId);
                setDragging(item, true);
                activeTouchDrag = {
                    pointerId: event.pointerId,
                    handle,
                    item,
                    id: itemId,
                    onMove,
                    target: null
                };
                updateTouchDragTarget(event.clientX, event.clientY);
                return;
            }

            if (nativePointerTypes.includes(event.pointerType)) {
                dragArmed = true;
            }
        });

        handle.addEventListener("pointermove", (event) => {
            if (!activeTouchDrag || activeTouchDrag.pointerId !== event.pointerId) {
                return;
            }
            event.preventDefault();
            maybeAutoScroll(event.clientY);
            updateTouchDragTarget(event.clientX, event.clientY);
        });

        handle.addEventListener("pointerup", (event) => {
            if (!activeTouchDrag || activeTouchDrag.pointerId !== event.pointerId) {
                dragArmed = false;
                return;
            }
            event.preventDefault();
            updateTouchDragTarget(event.clientX, event.clientY);
            const touchDrag = activeTouchDrag;
            const target = touchDrag.target;
            clearTouchDrag();
            dragArmed = false;
            if (!target) {
                return;
            }
            void touchDrag.onMove(target.id, target.placement, touchDrag.id);
        });

        handle.addEventListener("pointercancel", (event) => {
            if (!activeTouchDrag || activeTouchDrag.pointerId !== event.pointerId) {
                dragArmed = false;
                return;
            }
            clearTouchDrag();
            dragArmed = false;
        });

        handle.addEventListener("lostpointercapture", () => {
            if (!activeTouchDrag || activeTouchDrag.handle !== handle) {
                return;
            }
            clearTouchDrag();
            dragArmed = false;
        });

        item.addEventListener("dragstart", (event) => {
            if (!dragArmed) {
                event.preventDefault();
                return;
            }
            event.dataTransfer.effectAllowed = "move";
            event.dataTransfer.setData("text/plain", itemId);
            setDragging(item, true);
            activeNativeDrag = { id: itemId };
        });

        item.addEventListener("dragend", () => {
            dragArmed = false;
            setDragging(item, false);
            item.classList.remove(dropBeforeClass, dropAfterClass);
            activeNativeDrag = null;
        });

        item.addEventListener("dragover", (event) => {
            if (!activeNativeDrag || activeNativeDrag.id === itemId) {
                return;
            }
            event.preventDefault();
            event.dataTransfer.dropEffect = "move";
            const target = {
                item,
                id: itemId,
                placement: placementForPoint(item, event.clientY)
            };
            showDropTarget(target);
        });

        item.addEventListener("dragleave", (event) => {
            if (event.currentTarget !== event.target) {
                return;
            }
            item.classList.remove(dropBeforeClass, dropAfterClass);
        });

        item.addEventListener("drop", (event) => {
            event.preventDefault();
            item.classList.remove(dropBeforeClass, dropAfterClass);
            if (!activeNativeDrag || activeNativeDrag.id === itemId) {
                return;
            }
            const placement = placementForPoint(item, event.clientY);
            void onMove(itemId, placement, activeNativeDrag.id);
        });
    }

    return { bind };
}
