package com.github.libretube.ui.interfaces

interface PlayerGestureOptions {

    fun onSingleTap(areControlsLocked: Boolean)

    fun onDoubleTapCenterScreen()

    fun onDoubleTapLeftScreen()

    fun onDoubleTapRightScreen()

    fun onSwipeLeftScreen(distanceY: Float, positionY: Float)

    fun onSwipeRightScreen(distanceY: Float, positionY: Float)

    fun onSwipeCenterScreen(distanceY: Float, positionY: Float)

    fun onSwipeEnd()

    fun isShortsPlayback(): Boolean

    /** direction: 1 for next (swipe up), -1 for previous (swipe down). */
    fun onShortsSwipe(direction: Int)

    fun onZoom()

    fun onMinimize()

    fun onFullscreenChange(isFullscreen: Boolean)

    fun onLongPress()

    fun onLongPressEnd()

    /**
     *  Returns a pair of the width and height of the view this listener is used for
     *  These measures change when the screen orientation changes or fullscreen is entered, thus
     *  needs to be refreshed manually all the time when needed.
     */
    fun getViewMeasures(): Pair<Int, Int>
}
