package observer;

public class Client {
    public static void main(String[] args) {
        WeatherService weatherService = new WeatherService(30);

        IphoneUI ashokiphone = new IphoneUI(weatherService);

        MacUI ashokmac = new MacUI(weatherService);

        weatherService.updateTemp();


    }
}


