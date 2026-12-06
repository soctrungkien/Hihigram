package org.telegram.ui

import android.content.Context
import android.graphics.Canvas as AndroidCanvas
import android.os.Build
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
import org.telegram.ui.Components.glass.GlassTabView
import org.telegram.utils.glass.source.GlassSource
import tw.nekomimi.nekogram.helpers.MainTabsHelper

class LiquidMainTabsHost(
    context: Context,
    private val classicTabs: MainTabsLayout,
    private val pageRoot: View,
    private val pageSource: GlassSource,
) : FrameLayout(context) {

    private var composeView: ComposeView? = null
    private var tabViews: List<GlassTabView> by mutableStateOf(emptyList())
    private var selectedIndex by mutableIntStateOf(0)
    private var contentFrame by mutableIntStateOf(0)
    private var backdropFrame by mutableIntStateOf(0)
    private var darkTheme by mutableStateOf(false)
    private var pageBackgroundColor by mutableIntStateOf(android.graphics.Color.BLACK)
    private val pageLocation = IntArray(2)

    private val pageBackdrop = object : Backdrop {
        override val isCoordinatesDependent = true

        override fun DrawScope.drawBackdrop(
            density: Density,
            coordinates: LayoutCoordinates?,
            layerBlock: (GraphicsLayerScope.() -> Unit)?,
        ) {
            val frame = backdropFrame
            drawRect(Color(pageBackgroundColor))
            if (frame == 0 || coordinates == null || !coordinates.isAttached) return

            pageRoot.getLocationInWindow(pageLocation)
            val origin = Offset(pageLocation[0].toFloat(), pageLocation[1].toFloat())
            val localOrigin = coordinates.windowToLocal(origin)
            val localX = coordinates.windowToLocal(origin + Offset(100f, 0f))
            val localY = coordinates.windowToLocal(origin + Offset(0f, 100f))
            if (!localOrigin.isFinite || !localX.isFinite || !localY.isFinite) return

            withTransform({
                translate(localOrigin.x, localOrigin.y)
                scale((localX.x - localOrigin.x) / 100f, (localY.y - localOrigin.y) / 100f, Offset.Zero)
            }) {
                drawIntoCanvas {
                    pageSource.draw(it.nativeCanvas, 0f, 0f, pageRoot.width.toFloat(), pageRoot.height.toFloat())
                }
            }
        }
    }

    init {
        clipChildren = false
        clipToPadding = false
        addView(classicTabs)
    }

    fun isLiquidGlassEnabled(): Boolean = composeView != null

    fun setLiquidGlassEnabled(enabled: Boolean) {
        if (enabled == isLiquidGlassEnabled()) return
        classicTabs.setLiquidGlassEnabled(enabled)
        classicTabs.importantForAccessibility =
            if (enabled) IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS else IMPORTANT_FOR_ACCESSIBILITY_AUTO

        if (enabled) {
            val view = ComposeView(context).apply {
                clipChildren = false
                clipToPadding = false
                setContent { Tabs() }
            }
            composeView = view
            addView(view)
        } else {
            composeView?.let(::removeView)
            composeView = null
        }
        requestLayout()
        invalidate()
    }

    fun setTabs(tabs: Array<GlassTabView>, selected: Int) {
        tabViews = tabs.toList()
        setSelectedTab(selected)
    }

    fun setSelectedTab(selected: Int) {
        selectedIndex = selected.coerceIn(0, (tabViews.size - 1).coerceAtLeast(0))
    }

    fun updateTheme(dark: Boolean, background: Int) {
        darkTheme = dark
        pageBackgroundColor = background
    }

    fun invalidateBackdrop() {
        if (composeView != null) backdropFrame++
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        classicTabs.measure(widthMeasureSpec, heightMeasureSpec)
        val width = classicTabs.measuredWidth
        val height = classicTabs.measuredHeight
        composeView?.measure(
            MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY),
        )
        setMeasuredDimension(width, height)
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        classicTabs.layout(0, 0, width, height)
        composeView?.layout(0, 0, width, height)
        if (changed) {
            contentFrame++
            invalidateBackdrop()
        }
    }

    override fun dispatchDraw(canvas: AndroidCanvas) {
        val view = composeView
        if (view == null) {
            super.dispatchDraw(canvas)
        } else {
            drawChild(canvas, view, drawingTime)
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val view = composeView ?: return super.dispatchTouchEvent(event)
        return isEnabled && view.dispatchTouchEvent(event)
    }

    override fun onDescendantInvalidated(child: View, target: View) {
        super.onDescendantInvalidated(child, target)
        if (child === classicTabs && composeView != null) {
            removeCallbacks(invalidateTabContents)
            postOnAnimation(invalidateTabContents)
        }
    }

    private val invalidateTabContents = Runnable { contentFrame++ }

    override fun onDetachedFromWindow() {
        removeCallbacks(invalidateTabContents)
        super.onDetachedFromWindow()
    }

    @Composable
    private fun Tabs() {
        val tabs = tabViews
        if (tabs.isEmpty()) return
        Box(
            Modifier.fillMaxSize().padding(horizontal = MainTabsHelper.getMainTabsMargin().dp),
            contentAlignment = Alignment.Center,
        ) {
            key(tabs) {
                LiquidBottomTabs(
                    selectedTabIndex = selectedIndex,
                    onTabSelected = { tabs[it].performClick() },
                    onSelectedTabClick = { tabs[it].performClick() },
                    onSelectedTabLongClick = { tabs[it].performLongClick() },
                    backdrop = pageBackdrop,
                    tabsCount = tabs.size,
                    isLightTheme = !darkTheme,
                    tintSelectedContent = false,
                ) {
                    tabs.forEachIndexed { index, tab ->
                        LiquidBottomTab(
                            onClick = { tab.performClick() },
                            onLongClick = { tab.performLongClick() },
                            modifier = Modifier.semantics {
                                contentDescription = tab.tabTitle.toString()
                                selected = index == selectedIndex
                            },
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                contentFrame
                                if (tab.width > 0 && tab.height > 0) {
                                    drawIntoCanvas { canvas ->
                                        val nativeCanvas = canvas.nativeCanvas
                                        val save = nativeCanvas.save()
                                        nativeCanvas.translate(
                                            (size.width - tab.width) / 2f,
                                            (size.height - tab.height) / 2f,
                                        )
                                        tab.draw(nativeCanvas)
                                        nativeCanvas.restoreToCount(save)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        @JvmStatic
        fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }
}
