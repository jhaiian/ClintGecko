package com.jhaiian.clint.devtools

import org.json.JSONObject

object DevToolsEval {
    fun script(id: Int, expression: String): String = """
        (function(){
            var d = window.__clintDevTools;
            var format = window.__clintDevToolsFormat;
            if (!d || !format) return;
            try {
                d.log('result', format((0, eval)(${JSONObject.quote(expression)})), '', 0);
            } catch (e) {
                d.log('error', format(e), '', 0);
            }
            d.evalDone($id);
        })();
    """.trimIndent()
}
