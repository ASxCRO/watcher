package io.github.asxcro.watcher;

import nodomain.freeyourgadget.gadgetbridge.GBApplication;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice;
import nodomain.freeyourgadget.gadgetbridge.devices.huawei.*;
import nodomain.freeyourgadget.gadgetbridge.model.RecordedDataTypes;
import nodomain.freeyourgadget.gadgetbridge.activities.devicesettings.DeviceSettingsPreferenceConst;

interface WatchPort {
    WatchPort INSTANCE=new Bridge();
    enum DeviceCapabilities { Supported, Unsupported, Unknown, Experimental, RequiresPermission }
    void connect(GBDevice d);
    void disconnect(GBDevice d);
    void sync(GBDevice d);
    void lift(GBDevice d,boolean enable);
    void find(GBDevice d,boolean enable);
    DeviceCapabilities liftSupport(GBDevice d);
    final class Bridge implements WatchPort {
        public void connect(GBDevice d){GBApplication.deviceService(d).connect();}
        public void disconnect(GBDevice d){WatcherCore.cancel(d.getAddress());GBApplication.deviceService(d).disconnect();}
        public void sync(GBDevice d){GBApplication.deviceService(d).onFetchRecordedData(RecordedDataTypes.TYPE_SYNC|RecordedDataTypes.TYPE_WORKOUTS);}
        public DeviceCapabilities liftSupport(GBDevice d){
            if(d==null||!d.isInitialized()||!(d.getDeviceCoordinator() instanceof HuaweiCoordinator))return DeviceCapabilities.Unknown;
            return HuaweiDeviceStateManager.get(d).supportsActivateOnLift()?DeviceCapabilities.Supported:DeviceCapabilities.Unsupported;
        }
        public void lift(GBDevice d,boolean enable){
            if(liftSupport(d)!=DeviceCapabilities.Supported)throw new IllegalStateException();
            String key=DeviceSettingsPreferenceConst.PREF_LIFTWRIST_NOSHED;
            GBApplication.getDeviceSpecificSharedPrefs(d.getAddress()).edit().putBoolean(key,enable).apply();
            GBApplication.deviceService(d).onSendConfiguration(key);
        }
        public void find(GBDevice d,boolean enable){GBApplication.deviceService(d).onFindDevice(enable);}
    }
}
