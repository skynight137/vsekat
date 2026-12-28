package com.vsekat.space.widget

import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.AttributeSet
import android.view.Gravity
import android.view.MenuItem
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import com.vsekat.space.R

/**
 * Minimal in-house toolbar search overlay (replaces Ferfalk
 * SimpleSearchView). Hidden until the menu item is tapped;
 * typing filters live through [OnQueryTextListener].
 */
class SearchView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    interface OnQueryTextListener {
        fun onQueryTextChange(newText: String): Boolean
        fun onQueryTextCleared(): Boolean
        fun onQueryTextSubmit(query: String): Boolean
    }

    private var listener: OnQueryTextListener? = null
    private val editText: EditText

    var isSearchOpen: Boolean = false
        private set

    init {
        visibility = GONE
        setBackgroundColor(context.getColor(R.color.surface))
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL
            )
            setPadding(16, 8, 8, 8)
        }
        val back = ImageButton(context).apply {
            setImageResource(R.drawable.ic_search)
            background = null
            contentDescription = context.getString(R.string.search_close)
            setOnClickListener { closeSearch() }
        }
        editText = EditText(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            hint = context.getString(R.string.search_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setSingleLine(true)
            background = null
            setTextColor(context.getColor(R.color.primary_text))
            setHintTextColor(context.getColor(R.color.secondary_text))
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                    listener?.onQueryTextSubmit(text.toString())
                    true
                } else {
                    false
                }
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
                    val query = s?.toString() ?: ""
                    if (query.isEmpty()) listener?.onQueryTextCleared()
                    listener?.onQueryTextChange(query)
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        row.addView(back)
        row.addView(editText)
        addView(row)
    }

    fun setOnQueryTextListener(listener: OnQueryTextListener) {
        this.listener = listener
    }

    fun setMenuItem(item: MenuItem) {
        item.setOnMenuItemClickListener {
            openSearch()
            true
        }
    }

    fun openSearch() {
        isSearchOpen = true
        visibility = VISIBLE
        editText.requestFocus()
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
    }

    fun closeSearch() {
        isSearchOpen = false
        visibility = GONE
        setQuery("", false)
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(windowToken, 0)
    }

    fun setQuery(query: String, submit: Boolean) {
        if (editText.text.toString() != query) {
            editText.setText(query)
            editText.setSelection(query.length)
        }
        if (submit) listener?.onQueryTextSubmit(query)
    }
}
