package com.hyc.dd_monitor.views

import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.*
import com.hyc.dd_monitor.R

class GlobalVolumeDialog(context: Context, val ddLayout: DDLayout) : Dialog(context) {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_global_volume)

        val listView = findViewById<ListView>(R.id.global_volume_list_view);
        listView.adapter = object : BaseAdapter() {
            override fun getCount(): Int {
                return ddLayout.layoutPlayerCount
            }

            override fun getItem(p0: Int): Any {
                return p0
            }

            override fun getItemId(p0: Int): Long {
                return p0.toLong()
            }

            override fun getView(p0: Int, p1: View?, p2: ViewGroup?): View {
                val view = View.inflate(context, R.layout.dialog_volume_single, null)

                val p = ddLayout.players[p0]
                view.findViewById<TextView>(R.id.dialog_title).text = p.playerNameBtn.text

                val volume = (p.playerOptions.volume * 100f).toInt()
                val slider = view.findViewById<SeekBar>(R.id.dialog_volume_slider)
                slider.progress = volume
                val textView = view.findViewById<EditText>(R.id.dialog_volume_textview)
                textView.setText(volume.toString())
                textView.setOnClickListener { textView.selectAll() }

                // 用一个标记避免程序化 setText 触发 TextWatcher 造成循环
                var updatingText = false

                val applyInput: () -> Unit = {
                    val v = textView.text.toString().toIntOrNull()?.coerceIn(0, 100)
                        ?: slider.progress
                    updatingText = true
                    textView.setText(v.toString())
                    updatingText = false
                    if (slider.progress != v) {
                        slider.progress = v
                        p.volumeChangedListener.onProgressChanged(slider, v, true)
                        p.volumeChangedListener.onStopTrackingTouch(slider)
                    }
                }
                // 输入即实时生效，无需回车
                textView.addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        if (updatingText) return
                        val v = s?.toString()?.toIntOrNull() ?: return
                        val clamped = v.coerceIn(0, 100)
                        if (slider.progress == clamped) return
                        slider.progress = clamped
                        p.volumeChangedListener.onProgressChanged(slider, clamped, true)
                        p.volumeChangedListener.onStopTrackingTouch(slider)
                    }
                })
                textView.setOnEditorActionListener { _, actionId, _ ->
                    if (actionId == EditorInfo.IME_ACTION_DONE) {
                        applyInput()
                        true
                    } else false
                }
                textView.setOnFocusChangeListener { _, hasFocus ->
                    if (!hasFocus) applyInput()
                }

                slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener{
                    override fun onProgressChanged(p0: SeekBar?, p1: Int, p2: Boolean) {
                        slider.progress = p1
                        updatingText = true
                        textView.setText(p1.toString())
                        updatingText = false
                        p.volumeChangedListener.onProgressChanged(p0, p1, p2)
                    }

                    override fun onStartTrackingTouch(p0: SeekBar?) {
                        p.volumeChangedListener.onStartTrackingTouch(p0)
                    }

                    override fun onStopTrackingTouch(p0: SeekBar?) {
                        p.volumeChangedListener.onStopTrackingTouch(p0)
                    }

                })

                val muteBtn = view.findViewById<Button>(R.id.mute_btn)
                muteBtn.typeface = Typeface.createFromAsset(context.assets, "iconfont.ttf")
                muteBtn.setOnClickListener {
                    var v = 0
                    if (slider.progress == 0) {
                        v = 50
                    }
                    slider.progress = v
                    textView.setText(v.toString())
                    p.volumeChangedListener.onProgressChanged(slider, v, true)
                    p.volumeChangedListener.onStopTrackingTouch(slider)
                }

                return view
            }

        }
    }
}