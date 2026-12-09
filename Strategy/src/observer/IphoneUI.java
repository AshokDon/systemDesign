package observer;

public class IphoneUI implements WeatherSubscriber{

    public IphoneUI(WeatherService weatherService){
        weatherService.subscribe(this);
    }
    @Override
    public void onUpdateWeather(int newTemp) {
        System.out.println("Weather updated on MacUI = " + newTemp);
    }
}
