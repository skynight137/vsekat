package com.vsekat.space.util

import com.vsekat.space.data.AppsRepository
import com.vsekat.space.data.FakeLocationRepository
import com.vsekat.space.data.GmsRepository

import com.vsekat.space.view.apps.AppsFactory
import com.vsekat.space.view.fake.FakeLocationFactory
import com.vsekat.space.view.gms.GmsFactory
import com.vsekat.space.view.list.ListFactory



object InjectionUtil {

    private val appsRepository = AppsRepository()



    private val gmsRepository = GmsRepository()

    private val fakeLocationRepository = FakeLocationRepository()

    fun getAppsFactory() : AppsFactory {
        return AppsFactory(appsRepository)
    }

    fun getListFactory(): ListFactory {
        return ListFactory(appsRepository)
    }


    fun getGmsFactory():GmsFactory{
        return GmsFactory(gmsRepository)
    }

    fun getFakeLocationFactory():FakeLocationFactory{
        return FakeLocationFactory(fakeLocationRepository)
    }
}