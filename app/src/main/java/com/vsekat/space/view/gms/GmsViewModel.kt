package com.vsekat.space.view.gms

import androidx.lifecycle.MutableLiveData
import com.vsekat.space.bean.GmsBean
import com.vsekat.space.bean.GmsInstallBean
import com.vsekat.space.data.GmsRepository
import com.vsekat.space.view.base.BaseViewModel


class GmsViewModel(private val mRepo: GmsRepository) : BaseViewModel() {

    val mInstalledLiveData = MutableLiveData<List<GmsBean>>()

    val mUpdateInstalledLiveData = MutableLiveData<GmsInstallBean>()

    fun getInstalledUser() {
        launchOnUI {
            mRepo.getGmsInstalledList(mInstalledLiveData)
        }
    }

    fun installGms(userID: Int) {
        launchOnUI {
            mRepo.installGms(userID,mUpdateInstalledLiveData)
        }
    }

    fun uninstallGms(userID: Int) {
        launchOnUI {
            mRepo.uninstallGms(userID,mUpdateInstalledLiveData)
        }
    }

    fun wipeGms(userID: Int) {
        launchOnUI {
            mRepo.wipeGms(userID, mUpdateInstalledLiveData)
        }
    }
}