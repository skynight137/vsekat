package com.vsekat.space.view.list

import androidx.lifecycle.MutableLiveData
import com.vsekat.space.bean.InstalledAppBean
import com.vsekat.space.data.AppsRepository
import com.vsekat.space.view.base.BaseViewModel


class ListViewModel(private val repo: AppsRepository) : BaseViewModel() {

    val appsLiveData = MutableLiveData<List<InstalledAppBean>>()

    val loadingLiveData = MutableLiveData<Boolean>()

    fun getInstallAppList(userID: Int) {
        launchOnUI {
            loadingLiveData.postValue(true)
            repo.previewInstallList()
            repo.getInstalledAppList(userID, loadingLiveData, appsLiveData)
        }
    }
}
