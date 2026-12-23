import type { DnsProvider, SetupPlatform } from '../types';

export interface PlatformGuide {
  title: string;
  subtitle: string;
  steps: string[];
  commandLabel?: string;
  command?: string;
  resetLabel?: string;
  resetCommand?: string;
  downloadName?: string;
  downloadContent?: string;
  downloadLabel?: string;
  resetDownloadName?: string;
  resetDownloadContent?: string;
  verifyCommand?: string;
  note: string;
}

function buildWindowsBat(provider: DnsProvider): string {
  const [v4a, v4b] = provider.ipv4;
  const [v6a, v6b] = provider.ipv6;
  const safeName = provider.name.replace(/"/g, '');
  const lines = [
    '@echo off',
    'chcp 65001 >nul',
    'net session >nul 2>&1',
    'if %errorLevel% neq 0 (',
    '  echo Запрос прав администратора...',
    '  powershell -NoProfile -Command "Start-Process -FilePath \'%~f0\' -Verb RunAs"',
    '  exit /b',
    ')',
    `echo Установка DNS: ${safeName} (${v4a} / ${v4b})...`,
    'echo.',
    `powershell -NoProfile -ExecutionPolicy Bypass -Command "$a = Get-NetAdapter | Where-Object { $_.Status -eq 'Up' } | Sort-Object LinkSpeed -Descending | Select-Object -First 1; if (-not $a) { Write-Host 'Активный сетевой адаптер не найден.' -ForegroundColor Red; exit 1 }; Set-DnsClientServerAddress -InterfaceIndex $a.InterfaceIndex -ServerAddresses ('${v4a}','${v4b}'); try { Set-DnsClientServerAddress -InterfaceIndex $a.InterfaceIndex -ServerAddresses ('${v4a}','${v4b}','${v6a}','${v6b}') -ErrorAction Stop } catch {}; Clear-DnsClientCache; Write-Host ('Готово! Адаптер: ' + $a.Name) -ForegroundColor Green; Write-Host ('Активный IPv4 DNS: ' + ((Get-DnsClientServerAddress -InterfaceIndex $a.InterfaceIndex -AddressFamily IPv4).ServerAddresses -join ', '))"`,
    'echo.',
    'pause',
  ];
  return lines.join('\r\n');
}

function buildWindowsResetBat(): string {
  const lines = [
    '@echo off',
    'chcp 65001 >nul',
    'net session >nul 2>&1',
    'if %errorLevel% neq 0 (',
    '  echo Запрос прав администратора...',
    '  powershell -NoProfile -Command "Start-Process -FilePath \'%~f0\' -Verb RunAs"',
    '  exit /b',
    ')',
    'echo Сброс DNS на автоматический (DHCP)...',
    'echo.',
    `powershell -NoProfile -ExecutionPolicy Bypass -Command "$a = Get-NetAdapter | Where-Object { $_.Status -eq 'Up' } | Sort-Object LinkSpeed -Descending | Select-Object -First 1; if (-not $a) { Write-Host 'Активный сетевой адаптер не найден.' -ForegroundColor Red; exit 1 }; Set-DnsClientServerAddress -InterfaceIndex $a.InterfaceIndex -ResetServerAddresses; Clear-DnsClientCache; Write-Host ('Готово! DNS на адаптере ' + $a.Name + ' сброшен на автоматический.') -ForegroundColor Green"`,
    'echo.',
    'pause',
  ];
  return lines.join('\r\n');
}

export function buildPlatformGuide(
  provider: DnsProvider,
  platform: SetupPlatform
): PlatformGuide {
  const [v4a, v4b] = provider.ipv4;
  const [v6a, v6b] = provider.ipv6;

  switch (platform) {
    case 'windows':
      return {
        title: 'Windows 11 и Windows 10',
        subtitle: 'Проще всего — скачать .bat файл и запустить двойным кликом',
        steps: [
          'Нажмите «Скачать .bat» ниже — этот файл сам запросит права администратора (окно Windows «Да»).',
          'Запустите скачанный файл двойным кликом. Он найдет ваш активный интернет-адаптер (Ethernet или Wi-Fi), пропишет DNS и очистит кэш.',
          'Если нужно вернуть всё как было — нажмите «Скачать сброс .bat» и запустите его так же.',
          'Или просто скопируйте команду PowerShell ниже и вставьте в «Терминал (Администратор)» (Win + X).',
        ],
        commandLabel: `PowerShell — установить ${provider.name}`,
        command: `$a = Get-NetAdapter | Where-Object { $_.Status -eq 'Up' } | Sort-Object LinkSpeed -Descending | Select-Object -First 1
if (-not $a) { Write-Host "Активный адаптер не найден"; exit 1 }
Set-DnsClientServerAddress -InterfaceIndex $a.InterfaceIndex -ServerAddresses ("${v4a}","${v4b}")
try { Set-DnsClientServerAddress -InterfaceIndex $a.InterfaceIndex -ServerAddresses ("${v4a}","${v4b}","${v6a}","${v6b}") -ErrorAction Stop } catch {}
Clear-DnsClientCache
Write-Host "Готово! На '$($a.Name)' установлен DNS ${provider.name} (${v4a}, ${v4b})."`,
        resetLabel: 'Сбросить на автоматический DNS (DHCP)',
        resetCommand: `$a = Get-NetAdapter | Where-Object { $_.Status -eq 'Up' } | Sort-Object LinkSpeed -Descending | Select-Object -First 1
Set-DnsClientServerAddress -InterfaceIndex $a.InterfaceIndex -ResetServerAddresses
Clear-DnsClientCache
Write-Host "DNS на '$($a.Name)' сброшен на автоматический."`,
        downloadName: `set-dns-${provider.id}.bat`,
        downloadContent: buildWindowsBat(provider),
        downloadLabel: 'Скачать .bat',
        resetDownloadName: 'reset-dns-dhcp.bat',
        resetDownloadContent: buildWindowsResetBat(),
        verifyCommand: 'nslookup store.steampowered.com',
        note: 'В окне проверки (nslookup) в строке «Server / Address» должен появиться новый IP-адрес DNS. На Windows 11 также можно включить DoH в Параметры → Сеть и Интернет.',
      };

    case 'console':
      return {
        title: 'PlayStation 5, PS4 и Xbox',
        subtitle: 'Настройка вручную в параметрах сети консоли',
        steps: [
          `PS5 / PS4: Настройки → Сеть → Настройки → Установить соединение с Интернетом → выберите свою сеть → Настройки DNS → Вручную.`,
          `Укажите Основной DNS: ${v4a} и Дополнительный DNS: ${v4b}.`,
          'Xbox: Параметры → Общие → Параметры сети → Дополнительные параметры → Параметры DNS → Вручную.',
          'Сохраните настройки и выполните «Проверить соединение с Интернетом», чтобы обновить маршрут.',
        ],
        note: 'Консоли используют только IPv4 DNS в стандартном мастере. Для всех устройств дома сразу лучше указать эти адреса на роутере.',
      };

    case 'macos':
      return {
        title: 'macOS',
        subtitle: 'Через Терминал или Системные настройки → Сеть',
        steps: [
          'Откройте приложение «Терминал» (Spotlight → Terminal).',
          'Выполните команду ниже — при использовании Ethernet замените "Wi-Fi" на название вашего подключения.',
          'Для проверки введите scutil --dns | head -n 20.',
        ],
        commandLabel: `Terminal — установить ${provider.name} на Wi-Fi`,
        command: `networksetup -setdnsservers "Wi-Fi" ${v4a} ${v4b} ${v6a} ${v6b}
sudo dscacheutil -flushcache; sudo killall -HUP mDNSResponder`,
        resetLabel: 'Сбросить на автоматический DNS',
        resetCommand: `networksetup -setdnsservers "Wi-Fi" Empty
sudo dscacheutil -flushcache; sudo killall -HUP mDNSResponder`,
        verifyCommand: 'scutil --dns | grep "nameserver\\[" | head -n 4',
        note: 'Если вы подключены по кабелю, посмотреть точное имя интерфейса можно командой: networksetup -listallnetworkservices',
      };

    case 'android':
      return {
        title: 'Android 9+',
        subtitle: 'Встроенный Частный DNS (DNS-over-TLS)',
        steps: [
          'Откройте Настройки → Сеть и Интернет → Частный DNS-сервер (на Samsung: Подключения → Другие настройки → Персональный DNS-сервер).',
          'Выберите пункт «Имя хоста провайдера частного DNS-сервера».',
          provider.dotHost
            ? `Вставьте адрес: ${provider.dotHost} и нажмите «Сохранить».`
            : `У ${provider.name} нет публичного DoT-хоста — укажите IPv4 ${v4a} и ${v4b} вручную в свойствах Wi-Fi.`,
        ],
        commandLabel: provider.dotHost ? 'Хост Частного DNS (DoT)' : 'IPv4 адреса для Wi-Fi',
        command: provider.dotHost ? provider.dotHost : `${v4a}\n${v4b}`,
        note: 'Частный DNS работает одновременно для Wi-Fi и мобильного интернета (4G/5G), защищая запросы шифрованием.',
      };

    case 'ios':
      return {
        title: 'iPhone и iPad (iOS)',
        subtitle: 'Настройка DNS для Wi-Fi подключения',
        steps: [
          'Откройте Настройки → Wi-Fi и нажмите на значок (i) рядом с вашей сетью.',
          'Прокрутите вниз до пункта «Настройка DNS» и переключите режим на «Вручную».',
          `Удалите старые записи и добавьте два сервера: ${v4a} и ${v4b}.`,
          'Нажмите «Сохранить» в правом верхнем углу.',
        ],
        commandLabel: 'Серверы для добавления в iOS',
        command: `${v4a}\n${v4b}\n${v6a}\n${v6b}`,
        note: 'Для шифрованного DNS (DoH) на iOS и мобильной сети используйте официальное приложение или профиль конфигурации провайдера.',
      };

    case 'linux':
      return {
        title: 'Linux (NetworkManager / systemd)',
        subtitle: 'Быстрая настройка через nmcli или resolvectl',
        steps: [
          'Узнайте имя активного подключения командой: nmcli connection show --active',
          'Выполните команду ниже — она автоматически применит DNS к активному соединению.',
          'Проверьте активный DNS командой resolvectl status.',
        ],
        commandLabel: `nmcli — установить ${provider.name}`,
        command: `CONN="$(nmcli -t -f NAME connection show --active | head -n 1)"
nmcli connection modify "$CONN" ipv4.ignore-auto-dns yes ipv4.dns "${v4a} ${v4b}"
nmcli connection modify "$CONN" ipv6.ignore-auto-dns yes ipv6.dns "${v6a} ${v6b}"
nmcli connection up "$CONN"`,
        resetLabel: 'Вернуть DNS от роутера (DHCP)',
        resetCommand: `CONN="$(nmcli -t -f NAME connection show --active | head -n 1)"
nmcli connection modify "$CONN" ipv4.ignore-auto-dns no ipv4.dns ""
nmcli connection modify "$CONN" ipv6.ignore-auto-dns no ipv6.dns ""
nmcli connection up "$CONN"`,
        verifyCommand: 'resolvectl status | grep "DNS Servers"',
        note: 'Если вы используете systemd-resolved напрямую без NetworkManager, пропишите DNS в /etc/systemd/resolved.conf и перезапустите службу.',
      };

    case 'router':
      return {
        title: 'Wi-Fi роутер (все устройства сразу)',
        subtitle: 'Keenetic, ASUS, TP-Link, MikroTik',
        steps: [
          'Откройте панель управления роутера (обычно 192.168.1.1, 192.168.0.1 или my.keenetic.net).',
          'Переключитесь в раздел Интернет / WAN (не меняйте IP самого роутера — нужен именно блок DNS).',
          `Введите Основной DNS: ${v4a} и Дополнительный DNS: ${v4b}. Если поддерживается IPv6 — добавьте ${v6a} и ${v6b}.`,
          'Сохраните настройки и переподключите устройства к сети (или перезагрузите роутер).',
        ],
        commandLabel: 'DoH URL (для Keenetic, ASUS, OpenWrt)',
        command: provider.dohUrl,
        note: 'Настройка на роутере удобнее всего: DNS автоматически применится на ПК, консоли, смартфонах и ТВ.',
      };
  }
}

export function downloadTextFile(filename: string, content: string): void {
  const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  URL.revokeObjectURL(url);
}
