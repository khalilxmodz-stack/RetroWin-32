#define WIN32_LEAN_AND_MEAN
#include <windows.h>

static BOOL did_paint = FALSE;

static void write_success_marker(void)
{
    HANDLE file = CreateFileA("C:\\retrowin-2d-smoke.ok",
                              GENERIC_WRITE, FILE_SHARE_READ, NULL,
                              CREATE_ALWAYS, FILE_ATTRIBUTE_NORMAL, NULL);
    if (file != INVALID_HANDLE_VALUE)
    {
        static const char marker[] = "RETROWIN_2D_WINDOW_OK\r\n";
        DWORD written = 0;
        WriteFile(file, marker, (DWORD)(sizeof(marker) - 1), &written, NULL);
        CloseHandle(file);
    }
}

static LRESULT CALLBACK window_proc(HWND window, UINT message,
                                    WPARAM wparam, LPARAM lparam)
{
    switch (message)
    {
        case WM_CREATE:
            SetTimer(window, 1, 2500, NULL);
            return 0;

        case WM_PAINT:
        {
            PAINTSTRUCT paint;
            HDC dc = BeginPaint(window, &paint);
            RECT client;
            GetClientRect(window, &client);

            HBRUSH background = CreateSolidBrush(RGB(18, 22, 29));
            FillRect(dc, &client, background);
            DeleteObject(background);

            static const char heading[] = "RETROWIN 32 - WINDOWS GDI TEST";
            static const char caption[] = "2D window / text / GDI shapes";
            SetBkMode(dc, TRANSPARENT);
            SetTextColor(dc, RGB(242, 245, 239));
            TextOutA(dc, 28, 24, heading, (int)(sizeof(heading) - 1));

            HBRUSH green = CreateSolidBrush(RGB(164, 243, 107));
            HGDIOBJ old_brush = SelectObject(dc, green);
            Rectangle(dc, 32, 76, 190, 190);
            Ellipse(dc, 224, 76, 350, 202);
            SelectObject(dc, old_brush);
            DeleteObject(green);

            SetTextColor(dc, RGB(164, 243, 107));
            TextOutA(dc, 32, 220, caption, (int)(sizeof(caption) - 1));
            EndPaint(window, &paint);
            did_paint = TRUE;
            return 0;
        }

        case WM_TIMER:
            KillTimer(window, 1);
            if (did_paint) write_success_marker();
            DestroyWindow(window);
            return 0;

        case WM_DESTROY:
            PostQuitMessage(0);
            return 0;
    }

    return DefWindowProcA(window, message, wparam, lparam);
}

int WINAPI WinMain(HINSTANCE instance, HINSTANCE previous,
                   LPSTR command_line, int show_command)
{
    WNDCLASSA window_class;
    HWND window;
    MSG message;
    (void)previous;
    (void)command_line;

    ZeroMemory(&window_class, sizeof(window_class));
    window_class.lpfnWndProc = window_proc;
    window_class.hInstance = instance;
    window_class.lpszClassName = "RetroWin2DSmoke";
    window_class.hCursor = LoadCursor(NULL, IDC_ARROW);
    window_class.hbrBackground = (HBRUSH)(COLOR_WINDOW + 1);

    if (!RegisterClassA(&window_class)) return 10;

    window = CreateWindowExA(0, window_class.lpszClassName,
            "RetroWin - 2D Windows test", WS_OVERLAPPEDWINDOW,
            CW_USEDEFAULT, CW_USEDEFAULT, 440, 310,
            NULL, NULL, instance, NULL);
    if (!window) return 11;

    ShowWindow(window, show_command);
    UpdateWindow(window);

    ZeroMemory(&message, sizeof(message));
    {
        int result;
        while ((result = GetMessageA(&message, NULL, 0, 0)) > 0)
        {
            TranslateMessage(&message);
            DispatchMessageA(&message);
        }
        if (result < 0) return 12;
    }
    return (int)message.wParam;
}
