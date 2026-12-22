package com.rigatoni534.pastaboard.modules.hithere

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/** Hi there: does nothing, on purpose. */
class HiThereModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) = Unit
}
