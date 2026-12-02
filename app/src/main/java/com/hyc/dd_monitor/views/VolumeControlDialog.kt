package com.hyc.dd_monitor.views

import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import android.view.inputmethod.EditorInfo
import com.hyc.dd_monitor.R

class VolumeControlDialog(context: Context) : Dialog(context) {

    var onSeekBarListener: SeekBar.OnSeekBarChangeListener? = null
    var volume: Int = 100
    var title = "音量调节"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.dialog_volume_single)

        findViewById<TextView>(R.id.dialog_title).text = title

        val textView = findViewById<EditText>(R.id.dialog_volume_textview)
        textView.setText(volume.toString())

        // 用一个标记避免程序化 setText 触发 TextWatcher 造成循环
        var updatingText = false

        val slider = findViewById<SeekBar>(R.id.dialog_volume_slider)
        slider.progress = volume
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(p0: SeekBar?, p1: Int, p2: Boolean) {
                onSeekBarListener?.onProgressChanged(p0, p1, p2)
                updatingText = true
                textView.setText(p1.toString())
                updatingText = false
            }

            override fun onStartTrackingTouch(p0: SeekBar?) {
                onSeekBarListener?.onStartTrackingTouch(p0)
            }

            override fun onStopTrackingTouch(p0: SeekBar?) {
                onSeekBarListener?.onStopTrackingTouch(p0)
            }

        })

        val applyInput: () -> Unit = {
            val v = textView.text.toString().toIntOrNull()?.coerceIn(0, 100) ?: slider.progress
            updatingText = true
            textView.setText(v.toString())
            updatingText = false
            if (slider.progress != v) {
                slider.progress = v
                onSeekBarListener?.onProgressChanged(slider, v, true)
                onSeekBarListener?.onStopTrackingTouch(slider)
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
                onSeekBarListener?.onProgressChanged(slider, clamped, true)
                onSeekBarListener?.onStopTrackingTouch(slider)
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
        textView.setOnClickListener {
            textView.selectAll()
        }
        // 关闭弹窗（点外部 / 返回键）时兜底提交
        setOnDismissListener {
            applyInput()
        }

        val muteBtn = findViewById<Button>(R.id.mute_btn)
        muteBtn.typeface = Typeface.createFromAsset(context.assets, "iconfont.ttf")
        muteBtn.setOnClickListener {
            var v = 0
            if (slider.progress == 0) {
                v = 50
            }
            slider.progress = v
            onSeekBarListener?.onProgressChanged(slider, v, true)
            onSeekBarListener?.onStopTrackingTouch(slider)
        }
    }
}